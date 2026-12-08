"""Chrome DevTools client for the TOR smoke test."""
import base64
import hashlib
import json
import os
from pathlib import Path
import socket
import struct
import urllib.request


class DevTools:
    def __init__(self, url):
        from urllib.parse import urlparse
        endpoint = urlparse(url)
        self.socket = socket.create_connection((endpoint.hostname, endpoint.port), timeout=15)
        key = base64.b64encode(os.urandom(16)).decode()
        self.socket.sendall((f'GET {endpoint.path} HTTP/1.1\r\nHost: {endpoint.netloc}\r\nUpgrade: websocket\r\n'
                             f'Connection: Upgrade\r\nSec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n'
                             'Origin: http://localhost\r\n\r\n').encode())
        headers = b''
        while not headers.endswith(b'\r\n\r\n'):
            headers += self.socket.recv(1)
        expected = base64.b64encode(hashlib.sha1((key + '258EAFA5-E914-47DA-95CA-C5AB0DC85B11').encode()).digest())
        assert headers.startswith(b'HTTP/1.1 101 ') and expected in headers, headers
        self.sequence = 0
        self.events = []

    def send_frame(self, payload, opcode=1):
        mask = os.urandom(4)
        length = len(payload)
        header = bytes([0x80 | opcode, 0x80 | length]) if length < 126 else (
            bytes([0x80 | opcode, 0x80 | 126]) + struct.pack('!H', length) if length < 65536
            else bytes([0x80 | opcode, 0x80 | 127]) + struct.pack('!Q', length))
        self.socket.sendall(header + mask + bytes(value ^ mask[index % 4] for index, value in enumerate(payload)))

    def read(self, count):
        result = b''
        while len(result) < count:
            chunk = self.socket.recv(count - len(result))
            if not chunk:
                raise RuntimeError('Browser websocket closed')
            result += chunk
        return result

    def receive(self):
        first, second = self.read(2)
        size = second & 127
        if size == 126:
            size = struct.unpack('!H', self.read(2))[0]
        elif size == 127:
            size = struct.unpack('!Q', self.read(8))[0]
        mask = self.read(4) if second & 128 else None
        payload = self.read(size)
        if mask:
            payload = bytes(value ^ mask[index % 4] for index, value in enumerate(payload))
        if first & 15 == 9:
            self.send_frame(payload, 10)
            return self.receive()
        if first & 15 == 8:
            raise RuntimeError('Browser closed websocket')
        return json.loads(payload)

    def call(self, method, **params):
        self.sequence += 1
        sequence = self.sequence
        self.send_frame(json.dumps({'id': sequence, 'method': method, 'params': params}).encode())
        while True:
            message = self.receive()
            if message.get('id') == sequence:
                if 'error' in message:
                    raise RuntimeError(message['error'])
                return message.get('result', {})
            self.events.append(message)

    def evaluate(self, expression):
        result = self.call('Runtime.evaluate', expression=expression, returnByValue=True, awaitPromise=True)
        if 'exceptionDetails' in result:
            raise AssertionError(result['exceptionDetails'])
        return result.get('result', {}).get('value')

    def wait(self, expression):
        self.evaluate('''(async () => { const until = performance.now() + 9000;
            while (performance.now() < until) {
                if (''' + expression + ''') return true;
                await new Promise(resolve => setTimeout(resolve, 40));
            } throw new Error('Timeout: ' + ''' + json.dumps(expression) + '''); })()''')

    def set_value(self, selector, value, event='input'):
        self.evaluate('''(() => { const field = document.querySelector(''' + json.dumps(selector) + ''');
            if (!field) throw new Error('Missing field'); field.value = ''' + json.dumps(value) + ''';
            field.dispatchEvent(new Event(''' + json.dumps(event) + ''', {bubbles:true})); })()''')

    def click(self, selector):
        self.evaluate('document.querySelector(' + json.dumps(selector) + ').click()')

    def screenshot(self, path):
        result = self.call('Page.captureScreenshot', format='png', captureBeyondViewport=False)
        path.write_bytes(base64.b64decode(result['data']))

def get_json(base, path):
    with urllib.request.urlopen(base + path, timeout=5) as response:
        return json.load(response)


def find_browser():
    roots = [os.environ.get(key) for key in ('PROGRAMFILES', 'PROGRAMFILES(X86)', 'LOCALAPPDATA')]
    for root in filter(None, roots):
        for executable in ('Google/Chrome/Application/chrome.exe', 'Microsoft/Edge/Application/msedge.exe'):
            path = Path(root) / executable
            if path.is_file():
                return str(path)
    from shutil import which
    for name in ('google-chrome', 'chromium', 'chromium-browser'):
        if path := which(name):
            return path
    raise SystemExit('Chrome, Chromium or Edge is required.')
