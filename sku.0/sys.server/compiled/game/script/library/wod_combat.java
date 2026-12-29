package script.library;

import script.ai.ai_combat_movement;
import script.combat_engine;
import script.obj_id;

// GU19.2 encounter schedules. Keep the shared weapon profiles and ability data intact.
public class wod_combat extends script.base_script
{
    private static final String CHALLENGE = "wod.sisterChallenge";
    private static final String CAVE = "wod.centralCave";
    public static final String SCHEDULE = "wod.specialSchedule";

    private static final class Special
    {
        final String command;
        final int first;
        final int repeat;

        Special(String command, int first, int repeat)
        {
            this.command = command;
            this.first = first;
            this.repeat = repeat;
        }
    }

    // Seconds from entry, then seconds from a successful queue. Zero repeats means once.
    private static final Special[][] ROTATIONS = {
        {new Special("wod_ambush", 2, 0), new Special("wod_bleed", 6, 24), new Special("wod_avoid_damage", 10, 0)},
        {new Special("wod_force_run", 2, 0), new Special("wod_chain_cleave", 6, 18), new Special("wod_cripple", 10, 24)},
        {new Special("wod_agony", 5, 35), new Special("wod_stun", 10, 30), new Special("wod_force_drain", 15, 0)},
        {new Special("wod_poison_dart", 6, 30)},
        {new Special("wod_poison_shock", 8, 30)}
    };

    // Script variables belong to this NPC, never its weapon or current opponent.
    private static final int ROLE = 0;
    private static final int NEXT_CAST = 1;
    private static final int FIRST_DUE = 2;

    public static void armSister(obj_id npc) throws InterruptedException
    {
        utils.setScriptVar(npc, CHALLENGE, true);
    }

    public static void enter(obj_id self) throws InterruptedException
    {
        boolean challenge = utils.hasScriptVar(self, CHALLENGE);
        if (challenge)
        {
            utils.removeScriptVar(self, CHALLENGE);
        }
        else if (!hasObjVar(self, CAVE))
        {
            return;
        }
        if (isInvulnerable(self) || utils.hasScriptVar(self, SCHEDULE))
        {
            return;
        }
        String name = getCreatureName(self);
        int role;
        if (challenge && "wod_first_sister_aggro".equals(name))
        {
            role = 0;
        }
        else if (challenge && "wod_second_sister_aggro".equals(name))
        {
            role = 1;
        }
        else if (challenge && "wod_third_sister_aggro".equals(name))
        {
            role = 2;
        }
        else if (!challenge && "spider_nightsister_stalker".equals(name))
        {
            role = 3;
        }
        else if (!challenge && "spider_nightsister_web_dancer".equals(name))
        {
            role = 4;
        }
        else
        {
            return;
        }
        long now = System.currentTimeMillis();
        Special[] rotation = ROTATIONS[role];
        long[] schedule = new long[FIRST_DUE + rotation.length];
        schedule[ROLE] = role;
        for (int i = 0; i < rotation.length; ++i)
        {
            schedule[FIRST_DUE + i] = now + rotation[i].first * 1000L;
        }
        utils.setScriptVar(self, SCHEDULE, schedule);
    }

    public static void leave(obj_id self) throws InterruptedException
    {
        if (utils.hasScriptVar(self, SCHEDULE))
        {
            utils.removeScriptVar(self, SCHEDULE);
        }
        if (utils.hasScriptVar(self, CHALLENGE))
        {
            utils.removeScriptVar(self, CHALLENGE);
        }
    }

    private static boolean controlled(obj_id target) throws InterruptedException
    {
        if (getState(target, STATE_STUNNED) != 0 || getState(target, STATE_IMMOBILIZED) != 0)
        {
            return true;
        }
        String[] modifiers = movement.getAllModifiers(target);
        if (modifiers != null)
        {
            for (String mod : modifiers)
            {
                // isRoot also includes movement stuns.
                if (movement.isRoot(mod) || movement.isSnare(mod))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean eligible(String command, obj_id self, obj_id foe, float distance) throws InterruptedException
    {
        switch (command)
        {
            case "wod_ambush":
                return distance <= 48;
            case "wod_bleed":
                return distance <= 48 && !buff.hasBuff(foe, "sp_healing_reduction");
            case "wod_avoid_damage":
                return getHealth(self) <= getMaxHealth(self) / 2;
            case "wod_force_run":
                return distance > 8 && !ai_combat_movement.isAiImmobile(self)
                    && self.getScriptVars().getInt("ai.combat.moveMode") == ai_combat_movement.MOVEMODE_FOLLOW
                    && foe.equals(self.getScriptVars().getObjId("ai.combat.follow.target"))
                    && getMovementSpeed(self) > 0;
            case "wod_chain_cleave":
                return distance <= 4;
            case "wod_cripple":
            case "wod_poison_shock":
                return distance <= 4 && !controlled(foe);
            case "wod_agony":
                return distance <= 48 && !buff.hasBuff(foe, "wod_agony");
            case "wod_stun":
                return !controlled(foe);
            case "wod_force_drain":
                return distance <= 48 && getHealth(self) <= getMaxHealth(self) / 2;
            case "wod_poison_dart":
                return distance <= 48 && !buff.hasBuff(foe, "wod_poison_dot");
            default:
                return false;
        }
    }

    // Called only at a normal AI attack opportunity, after forced and pending actions.
    public static boolean trySpecial(obj_id self, obj_id foe) throws InterruptedException
    {
        long[] schedule = utils.getLongArrayScriptVar(self, SCHEDULE);
        long now = System.currentTimeMillis();
        if (schedule == null || now < schedule[NEXT_CAST] || !ai_lib.isInCombat(self)
            || isInvulnerable(self) || isDead(self) || isIncapacitated(self)
            || !isIdValid(foe) || !exists(foe) || isDead(foe) || isIncapacitated(foe)
            || !pvpCanAttack(self, foe) || !canSee(self, foe))
        {
            return false;
        }
        Special[] rotation = ROTATIONS[(int)schedule[ROLE]];
        float distance = getDistance(self, foe);
        if (distance < 0)
        {
            return false;
        }
        int chosen = -1;
        long oldest = Long.MAX_VALUE;
        obj_id recipient = foe;
        for (int i = 0; i < rotation.length; ++i)
        {
            long due = schedule[FIRST_DUE + i];
            String command = rotation[i].command;
            if (due > now || due >= oldest || !eligible(command, self, foe, distance))
            {
                continue;
            }
            combat_engine.combat_data data = combat_engine.getCombatData(command);
            if (data == null || getCooldownTimeLeft(self, getStringCrc(data.cooldownGroup)) > 0)
            {
                continue;
            }
            boolean onSelf = command.equals("wod_force_run") || command.equals("wod_avoid_damage");
            if (!onSelf)
            {
                range_info weapon = aiGetWeaponRangeInfo(getCurrentWeapon(self));
                if (distance < Math.max(weapon.minRange, data.minRange) || distance > Math.max(weapon.maxRange, data.maxRange))
                {
                    continue;
                }
            }
            if (combat.canPerformAction(command, self) == combat.ACTION_SUCCESS)
            {
                oldest = due;
                chosen = i;
                recipient = onSelf ? self : foe;
            }
        }
        if (chosen < 0)
        {
            return false;
        }
        Special special = rotation[chosen];
        if (!queueCommand(self, getStringCrc(special.command), recipient, "", COMMAND_PRIORITY_DEFAULT))
        {
            return false;
        }
        // A miss or resist still consumes this opportunity. Never replay missed intervals.
        schedule[NEXT_CAST] = now + 3000L;
        schedule[FIRST_DUE + chosen] = special.repeat == 0 ? Long.MAX_VALUE : now + special.repeat * 1000L;
        utils.setScriptVar(self, SCHEDULE, schedule);
        return true;
    }
}
