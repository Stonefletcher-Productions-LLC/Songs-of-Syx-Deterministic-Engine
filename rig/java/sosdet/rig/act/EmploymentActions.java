package sosdet.rig.act;

import init.type.WGROUP;
import settlement.main.SETT;
import settlement.room.main.RoomBlueprintIns;
import settlement.room.main.RoomInstance;
import settlement.room.main.employment.RoomEmployment;
import settlement.room.main.employment.RoomEmploymentSimple;
import settlement.room.main.employment.RoomEquip;
import settlement.room.main.job.ROOM_EMPLOY_AUTO;
import sosdet.game.cmd.Employment;
import sosdet.rig.Rig;
import util.data.INT.INTE;

/**
 * The rig's scripted player: employment actions, each the call the game's UI makes (SOS-34). Workplaces are named by
 * their room key (for example FARM_GRAIN), rooms by their key and their index among its rooms, work groups by their
 * index, equipment by its index (acting on the first workplace that uses it).
 */
public final class EmploymentActions {

    private EmploymentActions() {
    }

    /** Queues the action named by {@code a[0]} to run outside the step; false if this area has no such action. */
    public static boolean run(String[] a) {
        switch (a[0]) {
        case "empprio": { // empprio <room key> <0-30>: a workplace's master priority (room panel, priority table)
            String key = a[1];
            int v = Integer.parseInt(a[2]);
            Rig.later(() -> work(key).priority.set(v));
            return true;
        }
        case "empgroup": { // empgroup <room key> <group> <0-5>: a group card dropped on a priority (priority screen)
            String key = a[1];
            int g = Integer.parseInt(a[2]);
            int v = Integer.parseInt(a[3]);
            Rig.later(() -> {
                RoomEmployment e = work(key);
                WGROUP group = WGROUP.all().get(g);
                if (!Employment.groupPriority(e, group, v)) {
                    e.priorities.set(group, v);
                }
            });
            return true;
        }
        case "empgroupinc": { // empgroupinc <room key> <group> <+-1>: a row's or a column's arrow (priority screen)
            String key = a[1];
            int g = Integer.parseInt(a[2]);
            int by = Integer.parseInt(a[3]);
            Rig.later(() -> {
                RoomEmployment e = work(key);
                WGROUP group = WGROUP.all().get(g);
                if (!Employment.groupPriorityInc(e, group, by)) {
                    e.priorities.inc(group, by);
                }
            });
            return true;
        }
        case "emptargets": // emptargets: what the priority screen does after a drop
            Rig.later(() -> SETT.ROOMS().employment.setTargets());
            return true;
        case "empskill": { // empskill <room key> <group>: "set all priorities based on work skill"
            String key = a[1];
            int g = Integer.parseInt(a[2]);
            Rig.later(() -> {
                RoomEmployment e = work(key);
                WGROUP group = WGROUP.all().get(g);
                if (!Employment.prioOnSkill(e, group)) {
                    e.setPrioOnSkill(group);
                }
            });
            return true;
        }
        case "empfulfil": { // empfulfil <room key> <group>: "set all priorities based on fulfillment"
            String key = a[1];
            int g = Integer.parseInt(a[2]);
            Rig.later(() -> {
                RoomEmployment e = work(key);
                WGROUP group = WGROUP.all().get(g);
                if (!Employment.prioOnFulfillment(e, group)) {
                    e.setPrioOnFullfillment(group);
                }
            });
            return true;
        }
        case "empworkers": { // empworkers <room key> <room index> <n>: a room's worker slider
            String key = a[1];
            int i = Integer.parseInt(a[2]);
            int n = Integer.parseInt(a[3]);
            Rig.later(() -> {
                RoomInstance room = room(key, i);
                if (!Employment.workers(room, n)) {
                    room.employees().neededSet(n);
                }
            });
            return true;
        }
        case "empauto": { // empauto <room key> <room index> 1|0: a room's auto-employ button
            String key = a[1];
            int i = Integer.parseInt(a[2]);
            boolean on = a[3].equals("1");
            Rig.later(() -> {
                RoomInstance room = room(key, i);
                if (!Employment.autoEmploy(room, on)) {
                    ((ROOM_EMPLOY_AUTO) room.blueprint()).autoEmploy(room, on);
                }
            });
            return true;
        }
        case "empequip": { // empequip <equipment> <n>: the equipment screen's allocator
            int i = Integer.parseInt(a[1]);
            int n = Integer.parseInt(a[2]);
            Rig.later(() -> {
                RoomEquip eq = SETT.ROOMS().employment.equip.ALL.get(i);
                Employment.equipTargetInput(eq, eq.rooms().get(0)).set(n);
            });
            return true;
        }
        case "empequipinc": { // empequipinc <equipment> <+-1>: the equipment screen's category arrows
            int i = Integer.parseInt(a[1]);
            int by = Integer.parseInt(a[2]);
            Rig.later(() -> {
                RoomEquip eq = SETT.ROOMS().employment.equip.ALL.get(i);
                RoomEmploymentSimple e = eq.rooms().get(0);
                if (!Employment.equipTargetInc(eq, e, by)) {
                    eq.target(e).inc(by);
                }
            });
            return true;
        }
        case "empequipui": { // empequipui <equipment> <room key|-> plus|minus|full|zero: the allocator's click (GAllocator.click)
            int i = Integer.parseInt(a[1]);
            String key = a[2];
            String what = a[3];
            Rig.later(() -> {
                RoomEquip eq = SETT.ROOMS().employment.equip.ALL.get(i);
                RoomEmploymentSimple e = key.equals("-") ? eq.rooms().get(0) : blueprint(key).employment();
                INTE in = Employment.equipTargetInput(eq, e);
                // as GAllocator.click: the bounds read through the input, then set or the INTE's own inc
                if (what.equals("plus") && in.get() < in.max()) {
                    in.inc(1);
                } else if (what.equals("full") && in.get() < in.max()) {
                    in.set(in.max());
                } else if (what.equals("minus") && in.get() > in.min()) {
                    in.inc(-1);
                } else if (what.equals("zero") && in.get() > in.min()) {
                    in.set(0);
                }
            });
            return true;
        }
        case "empequipcat": { // empequipcat <equipment> <+-1>: a category's arrows, over every workplace that uses it
            int i = Integer.parseInt(a[1]);
            int by = Integer.parseInt(a[2]);
            Rig.later(() -> {
                RoomEquip eq = SETT.ROOMS().employment.equip.ALL.get(i);
                for (RoomEmploymentSimple e : eq.rooms()) {
                    if (!Employment.equipTargetInc(eq, e, by)) {
                        eq.target(e).inc(by);
                    }
                }
            });
            return true;
        }
        case "empequipnote": { // empequipnote <equipment>: each workplace's tools per worker, as stored, read and shown
            int i = Integer.parseInt(a[1]);
            Rig.later(() -> {
                RoomEquip eq = SETT.ROOMS().employment.equip.ALL.get(i);
                StringBuilder sb = new StringBuilder("empequipnote " + i + " " + eq.resource.key + ":");
                for (RoomEmploymentSimple e : eq.rooms()) {
                    RoomEquip.Target t = eq.target(e);
                    sb.append(' ').append(e.blueprint().key).append(" raw ").append(raw(t)).append(" get ")
                            .append(t.get()).append(" avail ").append(t.availableMax()).append(" max ").append(t.max())
                            .append(" shown ").append(Employment.equipTargetInput(eq, e).get()).append(" boosters ")
                            .append(t.boost() == null ? -1 : t.boost().all().size()).append(" need ")
                            .append(eq.targetI(e));
                    if (t.boost() != null) {
                        for (game.boosting.Booster b : t.boost().all()) {
                            sb.append(" [").append(b.info.name).append(' ')
                                    .append(b.get(game.faction.FACTIONS.player())).append(']');
                        }
                    }
                    sb.append(';');
                }
                sb.append(" techs");
                for (init.tech.TECH tech : init.tech.TECHS.ALL()) {
                    int level = game.faction.FACTIONS.player().tech().level(tech);
                    if (level > 0) {
                        sb.append(' ').append(tech.key).append('=').append(level);
                    }
                }
                Rig.note(sb.toString());
            });
            return true;
        }
        case "empprioclicks": { // empprioclicks <room key> <+-1> <n> [raw]: n quick clicks on a master priority's GTarget
            String key = a[1];
            int by = Integer.parseInt(a[2]);
            int n = Integer.parseInt(a[3]);
            boolean raw = a.length > 4 && a[4].equals("raw"); // raw: the GTarget on the priority itself (before the fix)
            Rig.later(() -> {
                RoomEmployment e = work(key);
                for (int k = 0; k < n; k++) {
                    if (raw) {
                        e.priority.inc(by);
                    } else {
                        Employment.priorityInput(e).inc(by);
                    }
                }
            });
            return true;
        }
        case "empgroupclicks": { // empgroupclicks <room key> <group> <+-1> <n> [raw]: n quick clicks on a row's arrow
            String key = a[1];
            int g = Integer.parseInt(a[2]);
            int by = Integer.parseInt(a[3]);
            int n = Integer.parseInt(a[4]);
            boolean raw = a.length > 5 && a[5].equals("raw"); // raw: counted from the game's value (before the fix)
            Rig.later(() -> {
                RoomEmployment e = work(key);
                WGROUP group = WGROUP.all().get(g);
                for (int k = 0; k < n; k++) {
                    boolean hooked = raw
                            ? Employment.groupPriority(e, group, Math.max(e.priorities.min(group),
                                    Math.min(e.priorities.max(group), e.priorities.get(group) + by)))
                            : Employment.groupPriorityInc(e, group, by);
                    if (!hooked) {
                        e.priorities.inc(group, by);
                    }
                }
            });
            return true;
        }
        case "empprionote": { // empprionote <room key> <group>: a workplace's master and group priority, stored and shown
            String key = a[1];
            int g = Integer.parseInt(a[2]);
            Rig.later(() -> {
                RoomEmployment e = work(key);
                WGROUP group = WGROUP.all().get(g);
                Rig.note("empprionote " + key + " " + g + ": master " + e.priority.get() + " shown "
                        + Employment.priorityShown(e, e.priority.get()) + ", group " + e.priorities.get(group)
                        + " shown " + Employment.groupPriorityShown(e, group, e.priorities.get(group)));
            });
            return true;
        }
        case "techfind": { // techfind <text>: notes each technology whose key holds the text, its index, level and max
            String text = a[1];
            Rig.later(() -> {
                StringBuilder sb = new StringBuilder("techfind " + text + ":");
                for (init.tech.TECH tech : init.tech.TECHS.ALL()) {
                    if (tech.key.contains(text)) {
                        sb.append(' ').append(tech.key).append(" #").append(tech.index()).append(' ')
                                .append(game.faction.FACTIONS.player().tech().level(tech)).append('/').append(tech.levelMax);
                    }
                }
                Rig.note(sb.toString());
            });
            return true;
        }
        default:
            return false;
        }
    }

    private static String raw(RoomEquip.Target t) {
        try {
            java.lang.reflect.Field f = RoomEquip.Target.class.getDeclaredField("i");
            f.setAccessible(true);
            return Integer.toString(f.getInt(t));
        } catch (ReflectiveOperationException ex) {
            return "?";
        }
    }

    private static RoomBlueprintIns<?> blueprint(String key) {
        return (RoomBlueprintIns<?>) SETT.ROOMS().collection.tryGet(key);
    }

    private static RoomEmployment work(String key) {
        return blueprint(key).employmentExtra();
    }

    private static RoomInstance room(String key, int index) {
        return blueprint(key).getInstance(index);
    }
}
