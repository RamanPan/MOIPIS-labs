package ru.moipis.workflow.old.statemachine.exception;

public final class NoApplicableTransitionException extends IllegalStateException {

    public NoApplicableTransitionException(String message) {
        super(message);
    }
}
