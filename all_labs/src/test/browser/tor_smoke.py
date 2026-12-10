"""Run from lab1 after the Java tests. Requires JAVA_HOME and Chrome."""
import json
import os
from pathlib import Path
import re
import subprocess
import time
from contextlib import ExitStack
from xml.etree import ElementTree

from tor_browser_support import DevTools, find_browser, get_json


def terminate(process):
    if process.poll() is None:
        process.terminate()
        process.wait(timeout=15)


def wait_for(probe, process):
    for _ in range(150):
        result = probe()
        if result:
            return result
        if process.poll() is not None:
            break
        time.sleep(0.1)
    raise RuntimeError("Startup failed. See target/tor-browser/*.log")


def run(browser, base, artifacts):
    browser.call("Page.enable")
    browser.call("Runtime.enable")
    browser.call("Page.navigate", url=base + "/tor.html")
    browser.wait("document.querySelectorAll('#equipment button').length === 3")
    browser.click("#equipment button:nth-child(2)")
    assert browser.evaluate("document.querySelector('#target').value") == "НС-704"
    assert browser.evaluate("document.querySelector('#journal-row') === null")
    assert browser.evaluate("document.querySelector('[name=meta-journalRow]') === null")

    def submit(action, value=None, error=False):
        browser.wait("!document.querySelector('#send').disabled")
        browser.set_value("#operation", action, "change")
        if value is not None:
            browser.set_value("[name=value]", str(value))
        browser.click("#send")
        browser.wait("!document.querySelector('#send').disabled && document.querySelector('#status').textContent !== 'Отправка…'")
        assert browser.evaluate("document.querySelector('#status').dataset.error") == str(error).lower()

    response = browser.evaluate("""
      fetch('/api/tor/commands', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ type: 'start', userId: 'morozov', objectId: 'НС-704',
          metadata: { journalRow: 37, work: 'Контрольный запуск' } })
      }).then(response => response.json())
    """)
    assert response["command"]["outcome"] == "SUCCESS"
    browser.click("#refresh")
    browser.wait("document.querySelector('#journal').textContent.includes('Контрольный запуск')")
    assert browser.evaluate("!document.querySelector('#journal').textContent.includes('37')")
    assert browser.evaluate("document.querySelector('[name=meta-journalRow]') === null")
    for node in ("ЭД-41", "ПУ-01"):
        browser.set_value("#target", node, "change")
        submit("start")
    browser.set_value("#target", "НС-704", "change")
    submit("action:begin")
    assert browser.evaluate("document.querySelectorAll('#journal a[href^=\"#entry-\"]').length") == 2
    browser.click('#journal a[href^="#entry-"]')
    browser.wait("document.querySelector(location.hash)?.textContent.includes('Начать ТОиР')")
    browser.evaluate("window.scrollTo(0, 0)")
    submit("update_parameter:temperature", 64)
    for node, measurement, value, action in (
        ("ЭД-41", "insulation", 28, "test_motor"),
        ("ПУ-01", "vibration", 2.3, "test_bearing"),
    ):
        browser.set_value("#target", node, "change")
        submit("update_parameter:" + measurement, value)
        submit("action:" + action)
    browser.set_value("#target", "НС-704", "change")
    submit("action:sign")
    browser.set_value("#user", "egorov", "change")
    browser.wait("Array.from(document.querySelector('#operation').options).some(o => o.value === 'action:accept')")
    submit("action:accept", error=True)
    assert "64" in browser.evaluate("document.querySelector('#status').textContent")
    browser.screenshot(artifacts / "rejected-acceptance.png")
    submit("action:rework")
    browser.set_value("#user", "morozov", "change")
    browser.wait("Array.from(document.querySelector('#operation').options).some(o => o.value === 'update_parameter:temperature')")
    submit("update_parameter:temperature", 42)
    for node, action in (("ЭД-41", "test_motor"), ("ПУ-01", "test_bearing")):
        browser.set_value("#target", node, "change")
        submit("action:" + action)
    browser.set_value("#target", "НС-704", "change")
    submit("action:sign")
    browser.set_value("#user", "egorov", "change")
    browser.wait("Array.from(document.querySelector('#operation').options).some(o => o.value === 'action:accept')")
    submit("action:accept")

    browser.set_value("#journal-object", "НС-704")
    browser.set_value("#journal-outcome", "SUCCESS")
    assert browser.evaluate("document.querySelector('#journal').textContent.includes('64 → 42')")
    exported = browser.evaluate("fetch(document.querySelector('a[download]').href).then(r => r.text())")
    entries = [json.loads(line) for line in exported.splitlines()]
    assert entries[-1]["after"] == "operating"
    assert entries[0]["metadata"]["journalRow"] == 37
    assert entries[-1]["roles"] == ["reviewer"]
    assert sum(entry["kind"] == "EVENT" for entry in entries) == 4
    snapshot = get_json(base, "/api/tor?userId=egorov")
    pump = next(item for item in snapshot["objects"] if item["id"] == "НС-704")
    assert pump["process"]["stateId"] == "operating"
    assert pump["values"]["temperature"] == 42
    browser.call("Emulation.setDeviceMetricsOverride", width=390, height=844,
                 deviceScaleFactor=1, mobile=True)
    overflow = browser.evaluate("""
      Array.from(document.querySelectorAll('main, main *'))
        .filter(el => el.getBoundingClientRect().right > 390)
        .map(el => [el.tagName, el.id, el.getBoundingClientRect().right])
    """)
    assert browser.evaluate("document.documentElement.scrollWidth === 390"), overflow
    browser.screenshot(artifacts / "mobile.png")
    browser.set_value("#user", "morozov", "change")
    browser.wait("!document.querySelector('#user').disabled")
    browser.click("#equipment button:nth-child(3)")
    submit("start")
    submit("action:begin", error=True)
    assert "ЭД-62" in browser.evaluate("document.querySelector('#status').textContent")
    assert "ПУ-14" in browser.evaluate("document.querySelector('#status').textContent")


def main():
    report = next(Path("target/surefire-reports").glob("TEST-*TorWebIntegrationTest.xml"))
    java_cp = ElementTree.parse(report).find("./properties/property[@name='java.class.path']").get("value")
    java = str(Path(os.environ["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java"))
    artifacts = Path("target/tor-browser").resolve()
    artifacts.mkdir(parents=True, exist_ok=True)
    with ExitStack() as stack:
        server_log = artifacts / "server.log"
        server = subprocess.Popen([java, "-cp", java_cp, "ru.moipis.workflow.web.TorWebApplication",
                                   "--port", "0"], cwd=artifacts,
                                  stdout=stack.enter_context(server_log.open("wb")), stderr=subprocess.STDOUT)
        stack.callback(terminate, server)
        base = wait_for(lambda: re.search(r"Task 3-2: (http://127\.0\.0\.1:\d+)",
                                          server_log.read_text(encoding="utf-8", errors="replace")), server).group(1)
        import tempfile
        profile = Path(stack.enter_context(tempfile.TemporaryDirectory(
            dir=artifacts, prefix="chrome-", ignore_cleanup_errors=os.name == "nt")))
        chrome = subprocess.Popen([find_browser(), "--headless=new", "--remote-debugging-port=0",
                                   "--remote-allow-origins=http://localhost", "--no-first-run",
                                   "--disable-gpu", "--window-size=1440,1000",
                                   "--user-data-dir=" + str(profile), "about:blank"],
                                  stdout=stack.enter_context((artifacts / "chrome.log").open("wb")),
                                  stderr=subprocess.STDOUT)
        stack.callback(terminate, chrome)
        chrome_log = artifacts / "chrome.log"
        port = wait_for(lambda: re.search(r"DevTools listening on ws://127\.0\.0\.1:(\d+)",
                                          chrome_log.read_text(encoding="utf-8", errors="replace")), chrome).group(1)
        tabs = get_json("http://127.0.0.1:" + port, "/json/list")
        browser = DevTools(next(tab["webSocketDebuggerUrl"] for tab in tabs if tab["type"] == "page"))
        stack.callback(browser.socket.close)
        run(browser, base, artifacts)
    print("TOR browser smoke passed")


if __name__ == "__main__":
    main()
