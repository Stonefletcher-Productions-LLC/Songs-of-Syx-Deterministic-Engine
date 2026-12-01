package sosdet.game.cmd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import sosdet.ai.CmdReader;
import sosdet.ai.CmdWriter;

/**
 * The Workers screens in a session (co-op, 2026-11-30): the priority arrows count from the value shown, so quick clicks
 * add up instead of each sending the old value plus one.
 */
class EmploymentSettingsTest {

    private static final long MS = 1_000_000L;
    /** A workplace's master priority: the command id, then its blueprint. */
    private static final byte[] PRIO = new CmdWriter(Employment.PRIORITY).i(12).bytes();
    /** A work group's priority in that workplace: the command id, its blueprint, the group. */
    private static final byte[] GROUP = new CmdWriter(Employment.GROUP_PRIORITY).i(12).i(3).bytes();

    private static int valueOf(byte[] payload, int args) {
        CmdReader r = new CmdReader(payload);
        for (int i = 0; i < args; i++) {
            r.i();
        }
        return r.i();
    }

    /** One +1 click as {@code priorityInc} makes it: from the value the input shows. */
    private static void click(PendingValues p, byte[] key, int actual, int by, long nanos) {
        int shown = p.shown(key, actual, 0, nanos);
        p.edit(key, Math.min(30, shown + by), actual, nanos);
    }

    @Test
    void quickClicksOnTheMasterPriorityAddUp() {
        PendingValues p = new PendingValues();
        click(p, PRIO, 10, 1, 0);
        click(p, PRIO, 10, 1, 80 * MS);
        click(p, PRIO, 10, 1, 160 * MS);
        assertEquals(13, p.shown(PRIO, 10, 0, 200 * MS));
        List<byte[]> due = p.due(0, 500 * MS, false);
        assertEquals(1, due.size());
        assertEquals(13, valueOf(due.get(0), 1));
    }

    @Test
    void aClickAfterTheFirstWentOutCountsFromIt() {
        PendingValues p = new PendingValues();
        click(p, GROUP, 2, 1, 0);
        assertEquals(1, p.due(0, 300 * MS, false).size());
        click(p, GROUP, 2, 1, 400 * MS); // before the first applies: the card shows 3, so this sends 4, not 3 again
        List<byte[]> due = p.due(0, 700 * MS, false);
        assertEquals(1, due.size());
        assertEquals(4, valueOf(due.get(0), 2));
    }

    @Test
    void theShownGroupPriorityReturnsToTheGamesOnceApplied() {
        PendingValues p = new PendingValues();
        click(p, GROUP, 2, -1, 0);
        byte[] sent = p.due(0, 300 * MS, false).get(0);
        p.reached(sent);
        assertTrue(p.isEmpty());
        assertEquals(1, p.shown(GROUP, 1, 0, 400 * MS));
    }
}
