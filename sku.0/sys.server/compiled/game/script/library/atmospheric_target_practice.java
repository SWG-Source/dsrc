package script.library;

import script.*;

// Fixed GU21.5 target practice rules. This is deliberately not an NPC override table.
public class atmospheric_target_practice extends script.base_script
{
    // Replicated TangibleObject condition; mirrored by the client targeting code.
    public static final int CONDITION_TARGET_PRACTICE = 0x20000000;
    public static final String SHIP_KILL = "atmosphericFlight.targetPracticeKill";
    public static final String ACTIVE_SHOOTER = "atmosphericFlight.targetPracticeShooter";
    public static final String SLOW_WARNING = "atmosphericFlight.targetPracticeWarning";
    public static final String HIT_FEEDBACK = "atmosphericFlight.targetPracticeHitFeedback";
    public static final float MINIMUM_SPEED = 7.0f;
    // Temporary test-server switch. Missing/false preserves the live speed rule.
    public static boolean diagnosticsEnabled() throws InterruptedException
    {
        return "true".equalsIgnoreCase(getConfigSetting("GameServer", "atmosphericRatDiagnostics"));
    }
    public static final float VISIBILITY_RANGE = 512.0f;
    public static final String[] RAT_TYPES = {
        "city_sewer_swamprat", "elite_mutant_womprat", "greater_desert_womprat",
        "lesser_desert_womprat", "mutant_womprat", "npe_rat", "scavenger_rat",
        "sickly_womprat", "tame_womprat", "twisted_womprat", "variegated_womprat",
        "womprat", "womprat_city", "womprat_plague"
    };

    public static boolean isRatType(String name)
    {
        for (String rat : RAT_TYPES)
        {
            if (rat.equals(name))
            {
                return true;
            }
        }
        return false;
    }

    public static boolean isEligibleRat(obj_id target) throws InterruptedException
    {
        return isIdValid(target) && exists(target) && isMob(target) && !isPlayer(target) &&
            isRatType(getCreatureName(target)) && !pet_lib.isPet(target) && !beast_lib.isBeast(target) &&
            !isIdValid(getMaster(target)) && !storyteller.isStorytellerNpc(target) &&
            !hasObjVar(target, "storytellerid") && !hasObjVar(target, SHIP_KILL) && !isDead(target) && !isIncapacitated(target) &&
            !isInvulnerable(target);
    }

    public static void refreshTargetCondition(obj_id target) throws InterruptedException
    {
        if (isEligibleRat(target))
        {
            setCondition(target, CONDITION_TARGET_PRACTICE);
            // Small creatures normally disappear at 64/128m. Reapply on spawn,
            // reload and world entry so visibility covers the 500m attack range.
            updateNetworkTriggerVolume(target, VISIBILITY_RANGE);
        }
        else
        {
            boolean wasTargetPractice = hasCondition(target, CONDITION_TARGET_PRACTICE);
            clearCondition(target, CONDITION_TARGET_PRACTICE);
            if (wasTargetPractice)
            {
                // Zero restores this creature's normal size-based visibility.
                updateNetworkTriggerVolume(target, 0.0f);
            }
        }
    }

    public static void handleShipHit(obj_id target, obj_id ship, int weaponIndex, boolean isMissile, boolean autoTurret) throws InterruptedException
    {
        if (isMissile || autoTurret || !isEligibleRat(target) || !isIdValid(ship) || !exists(ship) ||
            !space_utils.isPlayerControlledShip(ship) || !atmospheric_flight.isAtmosphericShip(ship))
        {
            return;
        }
        location shipLocation = getLocation(ship);
        location targetLocation = getLocation(target);
        if (shipLocation == null || targetLocation == null || isIdValid(targetLocation.cell) ||
            !shipLocation.area.equals(targetLocation.area) || getDistance(ship, target) > atmospheric_flight.GROUND_TO_AIR_RANGE)
        {
            return;
        }
        obj_id shooter = atmospheric_flight.getAirToGroundShooter(ship, weaponIndex, autoTurret);
        if (!isIdValid(shooter) || !exists(shooter) || !isPlayer(shooter) || !pvpCanAttack(shooter, target))
        {
            return;
        }
        // The authoritative projectile collision already enforces terrain/building occlusion.
        float speed = getShipCurrentSpeed(ship);
        boolean diagnostics = diagnosticsEnabled();
        if (diagnostics)
        {
            CustomerServiceLog("atmospheric_flight", "RAT_DIAG_SCRIPT_HIT|SHIP:" + ship + "|TARGET:" + target + "|WEAPON:" + weaponIndex + "|SPEED:" + speed);
        }
        if (Float.isNaN(speed) || Float.isInfinite(speed) || (!diagnostics && speed <= MINIMUM_SPEED))
        {
            int now = getGameTime();
            if (!utils.hasScriptVar(shooter, SLOW_WARNING) || utils.getIntScriptVar(shooter, SLOW_WARNING) <= now)
            {
                sendSystemMessageTestingOnly(shooter, "Keep your ship moving faster than running speed to hit rats during target practice.");
                utils.setScriptVar(shooter, SLOW_WARNING, now + 10);
            }
            return;
        }
        int slot = ship_chassis_slot_type.SCST_weapon_0 + weaponIndex;
        if (!isShipSlotInstalled(ship, slot) || isShipComponentDisabled(ship, slot))
        {
            return;
        }
        int damage = getRatDamage(ship, slot);
        if (damage < 1)
        {
            return;
        }
        // Limit attribution to the immediate native damage call; later on-foot kills are unaffected.
        utils.setScriptVar(target, ACTIVE_SHOOTER, shooter);
        try
        {
            int healthBefore = getAttrib(target, HEALTH);
            // doDamage() queues ground-combat damage; a passive rat may never
            // consume it, and attribution would be cleared before its callback.
            boolean accepted = applyAtmosphericRatDamage(shooter, target, damage);
            if (diagnostics)
            {
                CustomerServiceLog("atmospheric_flight", "RAT_DIAG_DAMAGE|SHIP:" + ship + "|TARGET:" + target +
                    "|REQUESTED:" + damage + "|ACCEPTED:" + accepted + "|BEFORE:" + healthBefore +
                    "|AFTER:" + (exists(target) ? getAttrib(target, HEALTH) : -1) +
                    "|KILL:" + (exists(target) && hasObjVar(target, SHIP_KILL)));
            }
            if (exists(target) && (hasObjVar(target, SHIP_KILL) || getAttrib(target, HEALTH) < healthBefore))
            {
                // A small blaster impact confirms damage, including a tolerated near miss.
                // This is cosmetic only; it neither explodes nor damages adjacent creatures.
                playClientEffectObj(shooter, "clienteffect/combat_bls_3_lt_blaster_hit_creature_01.cef", target, "");
            }
            // A kill is reported by the authoritative player's credit handler instead.
            if (exists(target) && !hasObjVar(target, SHIP_KILL))
            {
                int healthAfter = getAttrib(target, HEALTH);
                int now = getGameTime();
                if (!utils.hasScriptVar(shooter, HIT_FEEDBACK) || utils.getIntScriptVar(shooter, HIT_FEEDBACK) <= now)
                {
                    int applied = Math.max(0, healthBefore - healthAfter);
                    sendSystemMessageTestingOnly(shooter, applied > 0 ?
                        "Target practice: hit " + getCreatureName(target) + " for " + applied + " damage (health remaining: " + Math.max(0, healthAfter) + ")." :
                        "Target practice: bolt hit " + getCreatureName(target) + (accepted ? ", but no health damage was applied." : ", but the damage request was rejected."));
                    utils.setScriptVar(shooter, HIT_FEEDBACK, now + 1);
                }
            }
        }
        finally
        {
            utils.removeScriptVar(target, ACTIVE_SHOOTER);
        }
    }

    public static int getRatDamage(obj_id ship, int slot) throws InterruptedException
    {
        float minimum = getShipWeaponDamageMinimum(ship, slot);
        float maximum = getShipWeaponDamageMaximum(ship, slot);
        float efficiency = getShipComponentEfficiencyGeneral(ship, slot);
        float armor = getShipWeaponEffectivenessArmor(ship, slot);
        if (maximum <= 0.0f || efficiency <= 0.0f || armor <= 0.0f)
        {
            return 0;
        }
        float damage = rand(minimum * efficiency, maximum * efficiency) * armor;
        damage *= 1.0f + ((float)getEnhancedSkillStatisticModifierUncapped(ship, "ship_weapon_damage") / 100.0f);
        return Float.isNaN(damage) || Float.isInfinite(damage) ? 0 : Math.max(1, Math.round(damage));
    }

    public static void recordShipKill(obj_id target, obj_id killer) throws InterruptedException
    {
        if (!isRatType(getCreatureName(target)) || hasObjVar(target, SHIP_KILL) ||
            !isIdValid(killer) || !isPlayer(killer) ||
            utils.getObjIdScriptVar(target, ACTIVE_SHOOTER) != killer)
        {
            return;
        }
        setObjVar(target, SHIP_KILL, 1);
        refreshTargetCondition(target);
        removeObjVar(target, corpse.VAR_HAS_RESOURCE);
        dictionary credit = new dictionary();
        credit.put("rat", target);
        // Collection state belongs to the player's authoritative GameServer.
        messageTo(killer, "grantAtmosphericTargetPracticeKill", credit, 0.0f, true);
        CustomerServiceLog("atmospheric_flight", "TARGET_PRACTICE_KILL|SHOOTER:" + killer + "|RAT:" + target);
    }

    public static void grantKillCredit(obj_id killer) throws InterruptedException
    {
        boolean creditFailed = false;
        // Existing counter slots independently describe the five milestones.
        for (int stage = 1; stage <= 5; ++stage)
        {
            String slot = "bdg_gunner_target_practice_" + stage;
            if (hasCompletedCollectionSlot(killer, slot))
            {
                continue;
            }
            if (!modifyCollectionSlotValue(killer, slot, 1))
            {
                creditFailed = true;
                CustomerServiceLog("atmospheric_flight", "TARGET_PRACTICE_CREDIT_FAILED|SHOOTER:" + killer + "|SLOT:" + slot);
                continue;
            }
            if (hasCompletedCollectionSlot(killer, slot))
            {
                prose_package pp = new prose_package();
                prose.setStringId(pp, badge.SID_REWARD_BADGE);
                prose.setTU(pp, new string_id("collection_n", slot));
                prose.setTO(pp, new string_id("collection_n", "bdg_gunner_target_practice"));
                sendSystemMessageProse(killer, pp);
                badge.checkBadgeCount(killer);
            }
        }
        if (creditFailed)
        {
            sendSystemMessageTestingOnly(killer, "Target practice kill confirmed, but a Ship Gun Mastery counter could not be updated. Please report this.");
            return;
        }
        int[] milestones = { 25, 50, 100, 250, 400 };
        for (int stage = 1; stage <= milestones.length; ++stage)
        {
            String slot = "bdg_gunner_target_practice_" + stage;
            if (!hasCompletedCollectionSlot(killer, slot))
            {
                long progress = getCollectionSlotValue(killer, slot);
                sendSystemMessageTestingOnly(killer, "Target practice kill confirmed. Ship Gun Mastery: " + progress + "/" + milestones[stage - 1] + " toward the next badge (Collections > Badges). No loot or resources.");
                CustomerServiceLog("atmospheric_flight", "TARGET_PRACTICE_CREDIT|SHOOTER:" + killer + "|SLOT:" + slot + "|VALUE:" + progress);
                return;
            }
        }
        sendSystemMessageTestingOnly(killer, "Target practice kill confirmed. All five Ship Gun Mastery badges are complete. No loot or resources.");
        CustomerServiceLog("atmospheric_flight", "TARGET_PRACTICE_CREDIT|SHOOTER:" + killer + "|COMPLETE");
    }
}
