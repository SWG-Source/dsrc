package script.event.endgame;

import script.dictionary;
import script.library.beast_lib;
import script.library.pet_lib;
import script.library.utils;
import script.obj_id;

public class giant_combat extends script.base_script
{
    private static final String ATTACKERS = "endgame.giantAttackers";
    private static final int ACTIVE_SECONDS = 10;

    public int OnDefenderCombatAction(obj_id self, obj_id attacker, obj_id weapon, int combatResult) throws InterruptedException
    {
        if (isDead(self) || !isIdValid(attacker))
        {
            return SCRIPT_CONTINUE;
        }
        if (beast_lib.isBeast(attacker) || pet_lib.isPet(attacker))
        {
            attacker = getMaster(attacker);
        }
        if (!isIdValid(attacker) || !isPlayer(attacker))
        {
            return SCRIPT_CONTINUE;
        }

        // Each player counts once, including attacks by that player's pet. Proximity and NPC hate do not count.
        dictionary recent = utils.getDictionaryScriptVar(self, ATTACKERS);
        if (recent == null)
        {
            recent = new dictionary();
            utils.setScriptVar(self, ATTACKERS, recent);
            messageTo(self, "refreshAttackers", null, 1, false);
        }
        if (recent.put(attacker, getGameTime()) == null)
        {
            scaleCombat(self, recent.size());
        }
        return SCRIPT_CONTINUE;
    }

    public int refreshAttackers(obj_id self, dictionary params) throws InterruptedException
    {
        dictionary recent = utils.getDictionaryScriptVar(self, ATTACKERS);
        if (recent == null)
        {
            return SCRIPT_CONTINUE;
        }
        if (isDead(self))
        {
            utils.removeScriptVar(self, ATTACKERS);
            return SCRIPT_CONTINUE;
        }
        int count = recent.size();
        int cutoff = getGameTime() - ACTIVE_SECONDS;
        for (Object key : recent.keySet().toArray())
        {
            obj_id player = (obj_id)key;
            if (recent.getInt(player) <= cutoff || !exists(player) || !isPlayerConnected(player)
                    || isDead(player) || isIncapacitated(player))
            {
                recent.remove(player);
            }
        }
        if (count != recent.size())
        {
            scaleCombat(self, recent.size());
        }
        if (recent.size() == 0)
        {
            utils.removeScriptVar(self, ATTACKERS);
        }
        else
        {
            messageTo(self, "refreshAttackers", null, 1, false);
        }
        return SCRIPT_CONTINUE;
    }

    private void scaleCombat(obj_id self, int count) throws InterruptedException
    {
        // Ramp up to +147% damage and +2940 armor at 50, then taper to avoid immunity in larger raids.
        int extra = Math.max(0, count - 1);
        float weight = 98.0f * extra / (49 + extra);
        utils.setScriptVar(self, "private_damage_bonus", 0.03f * weight);
        utils.setScriptVar(self, "ai.combat.genProtectionBonus", 60.0f * weight);
    }
}
