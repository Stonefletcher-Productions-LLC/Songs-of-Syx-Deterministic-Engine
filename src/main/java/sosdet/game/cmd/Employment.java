package sosdet.game.cmd;

import java.util.List;

import init.type.WGROUP;
import settlement.main.SETT;
import settlement.room.main.Room;
import settlement.room.main.RoomBlueprint;
import settlement.room.main.RoomInstance;
import settlement.room.main.employment.RoomEmployment;
import settlement.room.main.employment.RoomEmploymentSimple;
import settlement.room.main.employment.RoomEquip;
import settlement.room.main.job.ROOM_EMPLOY_AUTO;
import snake2d.util.misc.CLAMP;
import sosdet.ai.CmdReader;
import sosdet.ai.CmdWriter;
import util.data.INT.INTE;

/**
 * Employment: work priorities, targets, auto-employ and staffing (ids 3000-3999).
 *
 * Several hooks sit at the UI call site rather than in the declaring method: {@code RoomEmploymentIns} is menu-unsafe;
 * the work-group priorities, {@code setPrioOnSkill/Fullfillment(WGROUP)} and {@code RoomEquip$Target.set} also run
 * when a game is built or loaded, outside the step, where a declaring-method hook would capture the load's own
 * resets; and one {@code ModuleEmployment} file covers the 19 {@code autoEmploy} overrides.
 */
public final class Employment {

    static final int PRIORITY = 3000;
    static final int GROUP_PRIORITY = 3001;
    static final int TARGETS = 3002;
    static final int PRIO_ON_SKILL = 3003;
    static final int PRIO_ON_FULFILLMENT = 3004;
    static final int WORKERS = 3005;
    static final int AUTO_EMPLOY = 3006;
    static final int EQUIP_TARGET = 3007;

    static final List<Command> ALL = List.of(
            new Command(PRIORITY, "workPriority", r -> {
                RoomEmployment e = employment(r);
                int value = r.i();
                if (e == null) {
                    return false;
                }
                e.priority.set(value);
                return true;
            }),
            new Command(GROUP_PRIORITY, "workGroupPriority", r -> {
                RoomEmployment e = employment(r);
                WGROUP g = group(r);
                int value = r.i();
                if (e == null) {
                    return false;
                }
                e.priorities.set(g, value);
                return true;
            }),
            new Command(TARGETS, "workTargets", r -> {
                SETT.ROOMS().employment.setTargets();
                return true;
            }),
            new Command(PRIO_ON_SKILL, "workPrioOnSkill", r -> {
                RoomEmployment e = employment(r);
                WGROUP g = group(r);
                if (e == null) {
                    return false;
                }
                e.setPrioOnSkill(g);
                return true;
            }),
            new Command(PRIO_ON_FULFILLMENT, "workPrioOnFulfillment", r -> {
                RoomEmployment e = employment(r);
                WGROUP g = group(r);
                if (e == null) {
                    return false;
                }
                e.setPrioOnFullfillment(g);
                return true;
            }),
            new Command(WORKERS, "roomWorkers", r -> {
                RoomInstance room = Args.room(r);
                int value = r.i();
                if (room == null || room.employees() == null) {
                    return false;
                }
                room.employees().neededSet(value);
                return true;
            }),
            new Command(AUTO_EMPLOY, "roomAutoEmploy", r -> {
                RoomInstance room = Args.room(r);
                boolean on = r.b();
                if (room == null || !(room.blueprint() instanceof ROOM_EMPLOY_AUTO)) {
                    return false;
                }
                ((ROOM_EMPLOY_AUTO) room.blueprint()).autoEmploy(room, on);
                return true;
            }),
            new Command(EQUIP_TARGET, "equipTarget", r -> {
                RoomEquip equip = SETT.ROOMS().employment.equip.ALL.get(r.i());
                RoomEmploymentSimple e = Args.blueprint(r).employment();
                int value = r.i();
                if (e == null) {
                    return false;
                }
                equip.target(e).set(value);
                return true;
            }));

    private Employment() {
    }

    /**
     * Hook in {@code RoomEmployment$Priority.set}: a workplace's master priority (room panel, priority table). A setting
     * (commands.md, Settings): its +/- buttons count from the value they show ({@link #priorityInput}, {@link #priorityInc}).
     */
    public static boolean priority(RoomEmployment e, int value) {
        if (!Commands.capturing()) {
            return false;
        }
        Commands.setting(priorityTarget(e), CLAMP.i(value, e.priority.min(), e.priority.max()), e.priority.get());
        return true;
    }

    /** A workplace's master priority as its inputs show it ({@link Commands#shown}). */
    public static int priorityShown(RoomEmployment e, int actual) {
        return Commands.nonePending() ? actual : Commands.shown(priorityTarget(e), actual);
    }

    /** Hook at the priority table's master priority arrows ({@code Priority.inc}): counts from the value shown. */
    public static boolean priorityInc(RoomEmployment e, int by) {
        RoomEmployment.Priority p = e.priority;
        return priority(e, CLAMP.i(priorityShown(e, p.get()) + by, p.min(), p.max()));
    }

    /**
     * What the master priority's {@code GTarget} inputs (room panel, priority screen row) edit instead of the priority
     * itself: it shows this PC's pending value, so its +/-1 and +/-5 count from what the player sees.
     */
    public static INTE priorityInput(RoomEmployment e) {
        RoomEmployment.Priority p = e.priority;
        return new INTE() {

            @Override
            public int get() {
                return priorityShown(e, p.get());
            }

            @Override
            public int min() {
                return p.min();
            }

            @Override
            public int max() {
                return p.max();
            }

            @Override
            public void set(int value) {
                p.set(value); // the hook in Priority.set makes it a command
            }
        };
    }

    private static CmdWriter priorityTarget(RoomEmployment e) {
        return employment(new CmdWriter(PRIORITY), e);
    }

    /** Hook at the priority screen's calls of {@code priorities.set}: a work group's priority in one workplace. A setting. */
    public static boolean groupPriority(RoomEmployment e, WGROUP g, int value) {
        if (!Commands.capturing()) {
            return false;
        }
        Commands.setting(groupPriorityTarget(e, g), CLAMP.i(value, e.priorities.min(g), e.priorities.max(g)),
                e.priorities.get(g));
        return true;
    }

    /** Hook at the priority screen's calls of {@code priorities.inc}: the value {@code INT_OE.inc} would set, from the shown one. */
    public static boolean groupPriorityInc(RoomEmployment e, WGROUP g, int by) {
        return groupPriority(e, g, CLAMP.i(groupPriorityShown(e, g, e.priorities.get(g)) + by, e.priorities.min(g),
                e.priorities.max(g)));
    }

    /** A work group's priority in one workplace as the priority screen shows it ({@link Commands#shown}). */
    public static int groupPriorityShown(RoomEmployment e, WGROUP g, int actual) {
        return Commands.nonePending() ? actual : Commands.shown(groupPriorityTarget(e, g), actual);
    }

    private static CmdWriter groupPriorityTarget(RoomEmployment e, WGROUP g) {
        return employment(new CmdWriter(GROUP_PRIORITY), e).i(g.index());
    }

    /** Hook in {@code RoomEmployments.setTargets}: the priority screen recomputes the city's work targets. */
    public static boolean targets() {
        if (!Commands.capturing()) {
            return false;
        }
        Commands.capture(new CmdWriter(TARGETS));
        return true;
    }

    /** Hook at {@code UIWorkPrio}'s call of {@code setPrioOnSkill(WGROUP)}: a priority from the group's skill. */
    public static boolean prioOnSkill(RoomEmployment e, WGROUP g) {
        if (!Commands.capturing()) {
            return false;
        }
        Commands.capture(employment(new CmdWriter(PRIO_ON_SKILL), e).i(g.index()));
        return true;
    }

    /** Hook at {@code UIWorkPrio}'s call of {@code setPrioOnFullfillment(WGROUP)}: a priority from what it likes. */
    public static boolean prioOnFulfillment(RoomEmployment e, WGROUP g) {
        if (!Commands.capturing()) {
            return false;
        }
        Commands.capture(employment(new CmdWriter(PRIO_ON_FULFILLMENT), e).i(g.index()));
        return true;
    }

    /** Hook at the room panel's calls of {@code RoomEmploymentIns.neededSet}: a room's target number of workers. */
    public static boolean workers(Room room, int value) {
        if (!Commands.capturing()) {
            return false;
        }
        int current = room instanceof RoomInstance && ((RoomInstance) room).employees() != null
                ? ((RoomInstance) room).employees().needed() : PendingValues.UNKNOWN;
        Commands.setting(Args.room(new CmdWriter(WORKERS), room), value, current);
        return true;
    }

    /** The room panels' worker inputs and buttons: the target they show and count from ({@link Commands#shown}). */
    public static int workersShown(Room room, int actual) {
        return Commands.nonePending() ? actual : Commands.shown(Args.room(new CmdWriter(WORKERS), room), actual);
    }

    /** Hook at the room panel's calls of {@code ROOM_EMPLOY_AUTO.autoEmploy(Room, boolean)}: auto-employ on or off. */
    public static boolean autoEmploy(Room room, boolean on) {
        if (!Commands.capturing()) {
            return false;
        }
        Commands.capture(Args.room(new CmdWriter(AUTO_EMPLOY), room).b(on));
        return true;
    }

    /** Hook at the equipment screens' calls of {@code RoomEquip$Target.set}: a workplace's tools per worker. */
    public static boolean equipTarget(RoomEquip equip, RoomEmploymentSimple e, int value) {
        if (!Commands.capturing()) {
            return false;
        }
        Commands.setting(equipTargetTarget(equip, e), value, equip.target(e).get());
        return true;
    }

    /** Hook at the equipment screen's calls of {@code Target.inc}: the value {@code INTE.inc} would set. */
    public static boolean equipTargetInc(RoomEquip equip, RoomEmploymentSimple e, int by) {
        RoomEquip.Target t = equip.target(e);
        return equipTarget(equip, e, CLAMP.i(equipTargetRead(equip, e, t) + by, t.min(), t.max()));
    }

    /**
     * The tools per worker an equipment input reads: the shown value capped at the level the city's technology allows,
     * as {@code Target.get} caps the stored one. Without the technology that level is 0 and every input reads 0 whatever
     * is stored (vanilla: the tooltip's "Current Available Max Level").
     */
    private static int equipTargetRead(RoomEquip equip, RoomEmploymentSimple e, RoomEquip.Target t) {
        return CLAMP.i(equipTargetShown(equip, e, t.get()), 0, t.availableMax());
    }

    /** The equipment screens' tools per worker as they show it ({@link Commands#shown}). */
    public static int equipTargetShown(RoomEquip equip, RoomEmploymentSimple e, int actual) {
        return Commands.nonePending() ? actual : Commands.shown(equipTargetTarget(equip, e), actual);
    }

    private static CmdWriter equipTargetTarget(RoomEquip equip, RoomEmploymentSimple e) {
        return Args.blueprint(new CmdWriter(EQUIP_TARGET).i(equip.index()), e.blueprint());
    }

    /**
     * What the equipment screens' allocator widget edits instead of the target itself: it reads the live target, and a
     * change becomes a command. The widget ({@code GAllocator}) is generic, so its own calls are not hooked.
     */
    public static INTE equipTargetInput(RoomEquip equip, RoomEmploymentSimple e) {
        RoomEquip.Target t = equip.target(e);
        return new INTE() {

            @Override
            public int get() {
                return equipTargetRead(equip, e, t);
            }

            @Override
            public int min() {
                return t.min();
            }

            @Override
            public int max() {
                return t.max();
            }

            @Override
            public void set(int value) {
                if (!equipTarget(equip, e, value)) {
                    t.set(value);
                }
            }
        };
    }

    /** A workplace's employment, by its room blueprint (fixed for the game). */
    private static CmdWriter employment(CmdWriter w, RoomEmploymentSimple e) {
        return Args.blueprint(w, e.blueprint());
    }

    private static RoomEmployment employment(CmdReader r) {
        RoomBlueprint b = Args.blueprint(r);
        return b != null && b.employment() instanceof RoomEmployment ? (RoomEmployment) b.employment() : null;
    }

    /** A work group (a race and a kind of subject), by its index among all groups (fixed for the game). */
    private static WGROUP group(CmdReader r) {
        return WGROUP.all().get(r.i());
    }
}
