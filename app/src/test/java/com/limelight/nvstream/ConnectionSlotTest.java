package com.limelight.nvstream;

import org.junit.Test;

import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

public class ConnectionSlotTest {
    private final Semaphore turn = new Semaphore(1);

    @Test
    public void connectionStoppedWhilePreparingNeverStarts() throws Exception {
        ConnectionSlot abandoned = new ConnectionSlot(turn);
        abandoned.stop();
        abandoned.release();
        assertFalse(abandoned.acquire());
        assertFalse(abandoned.isHeld());
        assertEquals(1, turn.availablePermits());
        assertTrue(new ConnectionSlot(turn).acquire());
    }

    @Test
    public void repeatedStopsGiveBackOneTurn() throws Exception {
        ConnectionSlot slot = new ConnectionSlot(turn);
        assertTrue(slot.acquire());
        assertEquals(0, turn.availablePermits());
        slot.stop();
        assertTrue(slot.isHeld());
        slot.release();
        slot.release();
        assertFalse(slot.isHeld());
        assertEquals(1, turn.availablePermits());
    }

    @Test(timeout = 10_000)
    public void connectionStoppedWhileWaitingLeavesTheTurnToTheNextOne() throws Exception {
        ConnectionSlot running = new ConnectionSlot(turn);
        assertTrue(running.acquire());
        ConnectionSlot waiting = new ConnectionSlot(turn);
        AtomicBoolean started = new AtomicBoolean(true);
        Thread thread = new Thread(() -> {
            try {
                started.set(waiting.acquire());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        thread.start();
        while (!turn.hasQueuedThreads()) {
            Thread.sleep(1);
        }
        waiting.stop();
        running.release();
        thread.join();
        assertFalse(started.get());
        assertEquals(1, turn.availablePermits());
    }
}
