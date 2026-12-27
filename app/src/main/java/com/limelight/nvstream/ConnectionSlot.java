package com.limelight.nvstream;

import java.util.concurrent.Semaphore;

/**
 * One connection's turn to use the native streaming core, which supports a single connection.
 * A connection that is stopped before its turn never starts, and gives back only what it holds.
 */
final class ConnectionSlot {
    private final Semaphore turn;
    private boolean stopped;
    private boolean held;

    ConnectionSlot(Semaphore turn) {
        this.turn = turn;
    }

    /** Waits for the previous connection. @return false if this one has been stopped meanwhile */
    boolean acquire() throws InterruptedException {
        if (isStopped()) {
            return false;
        }
        turn.acquire();
        synchronized (this) {
            held = !stopped;
            if (stopped) {
                turn.release();
            }
            return held;
        }
    }

    /** Prevents a connection that is still preparing from starting. */
    synchronized void stop() {
        stopped = true;
    }

    synchronized void release() {
        if (held) {
            held = false;
            turn.release();
        }
    }

    synchronized boolean isHeld() {
        return held;
    }

    private synchronized boolean isStopped() {
        return stopped;
    }
}
