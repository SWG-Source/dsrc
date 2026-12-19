package script.library;

import script.obj_id;
import script.prose_package;
import script.string_id;

public class atmospheric_combat_feedback extends script.base_script
{
    public static final string_id TURRET_IMPACT = new string_id("atmospheric_combat", "turret_impact");
    public static final string_id LAUNCHER_IMPACT = new string_id("atmospheric_combat", "launcher_impact");
    private static final string_id RAT_IMPACT = new string_id("atmospheric_combat", "rat_impact");

    public static void applyShipImpact(obj_id attacker, obj_id ship, float damage, string_id message) throws InterruptedException
    {
        applyShipImpact(attacker, ship, damage, message, 1.0f, 1.0f);
    }

    public static void applyShipImpact(obj_id attacker, obj_id ship, float damage, string_id message, float shieldRating, float armorRating) throws InterruptedException
    {
        obj_id pilot = getPilotId(ship);
        float[] before = getShipDamageState(ship);
        space_pilot_command.doNormalDamage(attacker, ship, damage, message == LAUNCHER_IMPACT, shieldRating, armorRating);
        float[] after = getShipDamageState(ship);
        int shields = Math.round(Math.max(0.0f, before[0] - after[0]));
        int components = Math.round(Math.max(0.0f, before[1] - after[1]));
        int chassis = Math.round(Math.max(0.0f, before[2] - after[2]));
        prose_package line = prose.getPackage(message, attacker, ship, components + " armor/components, " + chassis + " chassis", shields);
        if (isIdValid(pilot))
        {
            combat.sendCombatSpamMessageProse(pilot, line);
        }
        if (isPlayer(attacker) && attacker != pilot)
        {
            combat.sendCombatSpamMessageProse(attacker, line);
        }
        CustomerServiceLog("atmospheric_flight", "ATMOSPHERIC_IMPACT|SHIP:" + ship + "|ATTACKER:" + attacker +
            "|SHIELDS:" + shields + "|COMPONENTS:" + components + "|CHASSIS:" + chassis);
    }

    public static void reportGroundImpact(obj_id shooter, obj_id ship, obj_id target, int healthDamage) throws InterruptedException
    {
        combat.sendCombatSpamMessageProse(shooter, prose.getPackage(RAT_IMPACT, ship, target, healthDamage));
    }

    private static float[] getShipDamageState(obj_id ship) throws InterruptedException
    {
        float components = 0.0f;
        int[] slots = getShipChassisSlots(ship);
        if (slots != null)
        {
            for (int slot : slots)
            {
                if (isShipSlotInstalled(ship, slot))
                {
                    components += Math.max(0.0f, getShipComponentArmorHitpointsCurrent(ship, slot));
                    components += Math.max(0.0f, getShipComponentHitpointsCurrent(ship, slot));
                }
            }
        }
        return new float[] {
            Math.max(0.0f, getShipShieldHitpointsFrontCurrent(ship)) + Math.max(0.0f, getShipShieldHitpointsBackCurrent(ship)),
            components,
            Math.max(0.0f, getShipCurrentChassisHitPoints(ship))
        };
    }
}
