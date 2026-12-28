package script.library;

import script.*;

import java.util.Vector;

public class atmospheric_flight extends script.base_script
{
    public static final String CONFIG_SECTION = "GameServer";
    public static final String CONFIG_ENABLED = "atmosphericFlightEnabled";
    public static final String CONFIG_PLANETS = "atmosphericFlightPlanets";
    public static final String CONFIG_LAUNCH_ALTITUDE = "atmosphericFlightLaunchAltitude";
    public static final String CONFIG_COLLISION_DAMAGE_ENABLED = "atmosphericFlightCollisionDamageEnabled";
    public static final String CONFIG_PVP_ENABLED = "atmosphericFlightPvpEnabled";
    public static final String CONFIG_POB_ENABLED = "atmosphericFlightPobEnabled";
    public static final String OBJVAR_ACTIVE = "atmosphericFlight.active";
    public static final String OBJVAR_SPACE_TRANSITION_PENDING = "atmosphericFlight.spaceTransitionPending";
    public static final String OBJVAR_DESTRUCTION_PENDING = "atmosphericFlight.destructionPending";
    public static final String OBJVAR_DESTRUCTION_PILOT = "atmosphericFlight.destructionPilot";
    public static final String OBJVAR_DESTRUCTION_GROUND_LOCATION = "atmosphericFlight.destructionGroundLocation";
    public static final String OBJVAR_DESTRUCTION_SPACE_SCENE = "atmosphericFlight.destructionSpaceScene";
    public static final String OBJVAR_POB_LANDING_PENDING = "atmosphericFlight.pobLandingPending";
    public static final String OBJVAR_POB_LANDING_READY_AT = "atmosphericFlight.pobLandingReadyAt";
    public static final String OBJVAR_MISSILE_LAUNCHER = "atmosphericFlight.missileLauncher";
    public static final int FACTION_REBEL_HASH = 370444368;
    public static final int FACTION_IMPERIAL_HASH = -615855020;
    public static final float GROUND_TO_AIR_RANGE = 500.0f;
    // Rat practice and turret checks retain their own speed requirement.
    public static final float MINIMUM_SHIP_TO_GROUND_SPEED = 7.0f;
    public static final String GROUND_ATTACK_SPEED_WARNING = "atmosphericFlight.groundAttackSpeedWarning";
    public static final float DEFAULT_LAUNCH_ALTITUDE = 15.0f;
    public static final float ENTER_SPACE_ALTITUDE = 6000.0f;
    public static final float ENTER_SPACE_VERIFY_DELAY = 8.0f;
    public static final float DESTRUCTION_VERIFY_DELAY = 8.0f;
    private static final String LANDING_DEADLINE = "atmosphericFlight.landingDeadline";
    private static final String LANDING_SEQUENCE = "atmosphericFlight.landingSequence";
    public static final float POB_LANDING_PACK_DELAY = 1.0f;
    public static final float POB_LANDING_RELAUNCH_DELAY = 5.0f;
    public static final String[] LIVE_POB_CHASSIS = {
        "player_gunship_rebel",
        "player_gunship_imperial",
        "player_gunship_neutral",
        "player_ykl37r",
        "player_decimator",
        "player_sorosuub_space_yacht",
        "player_y8_mining_ship",
        "player_yt1300",
        "player_yt2400"
    };

    public atmospheric_flight()
    {
    }

    public static boolean isEnabled() throws InterruptedException
    {
        return "true".equalsIgnoreCase(getConfigSetting(CONFIG_SECTION, CONFIG_ENABLED));
    }

    public static boolean isCollisionDamageEnabled() throws InterruptedException
    {
        return "true".equalsIgnoreCase(getConfigSetting(CONFIG_SECTION, CONFIG_COLLISION_DAMAGE_ENABLED));
    }

    public static boolean isPvpEnabled() throws InterruptedException
    {
        return "true".equalsIgnoreCase(getConfigSetting(CONFIG_SECTION, CONFIG_PVP_ENABLED));
    }

    public static boolean isPobEnabled() throws InterruptedException
    {
        return "true".equalsIgnoreCase(getConfigSetting(CONFIG_SECTION, CONFIG_POB_ENABLED));
    }

    // Ship eligibility is evaluated separately from the identity of the gunner doing damage.
    public static obj_id getPvpOwner(obj_id ship) throws InterruptedException
    {
        obj_id owner = getOwner(ship);
        return isIdValid(owner) && exists(owner) && isPlayer(owner) && space_transition.getContainingShip(owner) == ship ? owner : null;
    }

    public static obj_id getGuildPvpParticipant(obj_id ship) throws InterruptedException
    {
        if (space_utils.isShipWithInterior(ship))
        {
            return getPvpOwner(ship);
        }
        obj_id pilot = getPilotId(ship);
        return isIdValid(pilot) && exists(pilot) && isPlayer(pilot) ? pilot : null;
    }

    public static boolean isGroundShipDuel(obj_id player, obj_id ship) throws InterruptedException
    {
        obj_id owner = getPvpOwner(ship);
        return pvpIsDueling(player, ship) || (isIdValid(owner) && pvpIsDueling(player, owner));
    }

    public static boolean isBountyOpponent(obj_id a, obj_id b) throws InterruptedException
    {
        return isIdValid(a) && isIdValid(b) && a != b &&
            ((isBeingHuntedByBountyHunter(b, a) && isIdValid(bounty_hunter.getBountyMission(a, b))) ||
             (isBeingHuntedByBountyHunter(a, b) && isIdValid(bounty_hunter.getBountyMission(b, a))));
    }

    public static boolean isFactionalOpponent(obj_id player, obj_id ship) throws InterruptedException
    {
        if (!hasObjVar(ship, "spaceFaction.overt") || !hasObjVar(ship, "spaceFaction.FactionOverride") || pvpGetType(ship) != PVPTYPE_DECLARED)
        {
            return false;
        }
        int ground = pvpGetAlignedFaction(player);
        if (ground == 0 && pvpNeutralIsMercenaryDeclared(player))
        {
            ground = pvpNeutralGetMercenaryFaction(player);
        }
        else if (pvpGetType(player) != PVPTYPE_DECLARED)
        {
            return false;
        }
        int air = getIntObjVar(ship, "spaceFaction.FactionOverride");
        return (ground == FACTION_REBEL_HASH && air == FACTION_IMPERIAL_HASH) ||
               (ground == FACTION_IMPERIAL_HASH && air == FACTION_REBEL_HASH);
    }

    // SWG-291 publishes character state shared with PvpRuleSetShip. Never substitute
    // the ground permission list or accept stale state from a previous guild.
    private static boolean hasSpaceGuildState(obj_id player, int guildId, String readyAt) throws InterruptedException
    {
        return guildId != 0 && getIntObjVar(player, "guild.space.id") == guildId &&
            hasObjVar(player, readyAt) && getIntObjVar(player, readyAt) <= getCalendarTime();
    }

    public static boolean isGuildWarOpponent(obj_id a, obj_id b) throws InterruptedException
    {
        if (!isIdValid(a) || !isIdValid(b))
        {
            return false;
        }
        int first = getGuildId(a);
        int second = getGuildId(b);
        return first != second && hasSpaceGuildState(a, first, "guild.space.warReadyAt") &&
            hasSpaceGuildState(b, second, "guild.space.warReadyAt") &&
            getIntObjVar(a, "guild.space.warEnabled") == 1 && getIntObjVar(b, "guild.space.warEnabled") == 1 &&
            guild.hasDeclaredWarAgainst(first, second) && guild.hasDeclaredWarAgainst(second, first);
    }

    // Membership bits run A through D. Pair bits run AB, AC, AD, BC, BD, CD.
    public static int getGuildSquads(obj_id player) throws InterruptedException
    {
        return isIdValid(player) && hasSpaceGuildState(player, getGuildId(player), "guild.space.squadReadyAt")
            ? getIntObjVar(player, "guild.space.squads") & 15 : 0;
    }

    public static int getGuildSquadMatchups(obj_id a, obj_id b) throws InterruptedException
    {
        if (!isIdValid(a) || !isIdValid(b) || a == b || getGuildId(a) != getGuildId(b))
        {
            return 0;
        }
        int first = getGuildSquads(a);
        int second = getGuildSquads(b);
        if (first == 0 || second == 0)
        {
            return 0;
        }
        int enabled = getIntObjVar(a, "guild.space.pairs") & getIntObjVar(b, "guild.space.pairs");
        int matches = 0;
        int pair = 1;
        for (int left = 1; left < 8; left <<= 1)
        {
            for (int right = left << 1; right <= 8; right <<= 1, pair <<= 1)
            {
                if (((first & left) != 0 && (second & right) != 0) || ((first & right) != 0 && (second & left) != 0))
                {
                    matches |= enabled & pair;
                }
            }
        }
        return matches;
    }

    private static boolean isGroundShipOpponent(obj_id player, obj_id ship) throws InterruptedException
    {
        // Preserve PvpInternal's global veto even when a character-to-character
        // check cannot represent the ship's relationship.
        String disabled = getConfigSetting(CONFIG_SECTION, "pvpDisableCombat");
        if ("true".equalsIgnoreCase(disabled) || "1".equals(disabled) ||
            !isPlayer(player) || isIdValid(space_transition.getContainingShip(player)) || hasObjVar(ship, "intInvincible"))
        {
            return false;
        }
        obj_id participant = getGuildPvpParticipant(ship);
        if (!isIdValid(participant) || player == participant || group.inSameGroup(player, participant))
        {
            return false;
        }
        return isGroundShipDuel(player, ship) || isFactionalOpponent(player, ship) ||
            isBountyOpponent(player, getPvpOwner(ship)) || isGuildWarOpponent(player, participant) ||
            getGuildSquadMatchups(player, participant) != 0;
    }

    // Called only for the fatal player launcher hit, before recovery can remove the crew.
    public static void onGroundMissileKill(obj_id attacker, obj_id ship) throws InterruptedException
    {
        bounty_hunter.resolveSpaceKill(attacker, getPvpOwner(ship), isGroundShipDuel(attacker, ship));
        recordMixedGuildKill(attacker, getGuildPvpParticipant(ship));
        obj_id defender = getPilotId(ship);
        if (isIdValid(defender) && attacker != defender && isFactionalOpponent(attacker, ship))
        {
            gcw.grantSpacePvpKillCredit(defender, new obj_id[]{attacker});
        }
    }

    public static void recordMixedGuildKill(obj_id killer, obj_id victim) throws InterruptedException
    {
        if (isGuildWarOpponent(killer, victim))
        {
            guildUpdateGuildWarKillTracking(killer, victim);
        }
    }

    public static boolean isEligibleGroundMissileTarget(obj_id player, obj_id ship) throws InterruptedException
    {
        return getGroundMissileTargetFailure(player, ship, true) == null;
    }

    public static String getGroundMissileTargetFailure(obj_id player, obj_id ship, boolean requireLineOfSight) throws InterruptedException
    {
        if (!isPvpEnabled())
        {
            return "Atmospheric PvP is disabled.";
        }
        if (!isIdValid(player) || !isIdValid(ship) || !exists(ship) || !isAtmosphericShip(ship) || !space_utils.isPlayerControlledShip(ship))
        {
            return "Target an active player-controlled atmospheric ship.";
        }

        if (battlefield.getBattlefield(player) != null)
        {
            return "You cannot attack an atmospheric ship from inside a battlefield.";
        }

        if (!isGroundShipOpponent(player, ship))
        {
            return "That atmospheric ship is not a valid PvP opponent.";
        }
        if (getDistance(player, ship) > GROUND_TO_AIR_RANGE)
        {
            return "The atmospheric ship is more than 500 meters away.";
        }
        if (requireLineOfSight && !canSee(player, ship))
        {
            return "The atmospheric ship is not in line of sight.";
        }
        return null;
    }

    public static obj_id[] getEligibleGroundMissileTargets(obj_id player) throws InterruptedException
    {
        obj_id[] nearby = getObjectsInRange(player, GROUND_TO_AIR_RANGE);
        Vector targets = new Vector();
        if (nearby != null)
        {
            for (obj_id object : nearby)
            {
                if (isEligibleGroundMissileTarget(player, object))
                {
                    targets.add(object);
                }
            }
        }

        for (int i = 0; i < targets.size(); ++i)
        {
            for (int j = i + 1; j < targets.size(); ++j)
            {
                obj_id left = (obj_id)targets.get(i);
                obj_id right = (obj_id)targets.get(j);
                if (getDistance(player, right) < getDistance(player, left))
                {
                    targets.set(i, right);
                    targets.set(j, left);
                }
            }
        }
        return (obj_id[])targets.toArray(new obj_id[targets.size()]);
    }

    public static void cycleGroundMissileTarget(obj_id player, int direction) throws InterruptedException
    {
        obj_id[] targets = getEligibleGroundMissileTargets(player);
        if (targets == null || targets.length == 0)
        {
            setLookAtTarget(player, null);
            sendSystemMessageTestingOnly(player, "No attackable atmospheric ship is within 500 meters.");
            return;
        }

        obj_id current = getLookAtTarget(player);
        int index = -1;
        for (int i = 0; i < targets.length; ++i)
        {
            if (targets[i] == current)
            {
                index = i;
                break;
            }
        }

        if (direction == 0 || index < 0)
        {
            index = direction < 0 ? targets.length - 1 : 0;
        }
        else
        {
            index = (index + direction + targets.length) % targets.length;
        }
        setLookAtTarget(player, targets[index]);
    }

    public static obj_id getAirToGroundShooter(obj_id ship, int weaponIndex, boolean fromPlayerAutoTurret) throws InterruptedException
    {
        if (!isIdValid(ship) || fromPlayerAutoTurret || weaponIndex < 0 || weaponIndex > 7)
        {
            return null;
        }

        String directSlot = "ship_gunner" + weaponIndex;
        obj_id gunner = getObjectInSlot(ship, directSlot);
        if (isIdValid(gunner) && isPlayer(gunner))
        {
            return gunner;
        }

        obj_id[] shipContents = getContents(ship);
        if (shipContents != null)
        {
            String pobSlot = directSlot + "_pob";
            for (obj_id shipContent : shipContents)
            {
                String templateName = isIdValid(shipContent) ? getTemplateName(shipContent) : null;
                if (templateName == null || !templateName.startsWith("object/cell/"))
                {
                    continue;
                }
                obj_id[] cellContents = getContents(shipContent);
                if (cellContents == null)
                {
                    continue;
                }
                for (obj_id cellContent : cellContents)
                {
                    gunner = getObjectInSlot(cellContent, pobSlot);
                    if (isIdValid(gunner) && isPlayer(gunner))
                    {
                        return gunner;
                    }
                }
            }
        }

        obj_id pilot = getPilotId(ship);
        return isIdValid(pilot) && isPlayer(pilot) ? pilot : null;
    }

    public static boolean isShipToGroundSpeedAllowed(float speed)
    {
        return !Float.isNaN(speed) && !Float.isInfinite(speed) && speed > MINIMUM_SHIP_TO_GROUND_SPEED;
    }

    public static void warnShipToGroundSpeed(obj_id shooter) throws InterruptedException
    {
        int now = getGameTime();
        if (!utils.hasScriptVar(shooter, GROUND_ATTACK_SPEED_WARNING) || utils.getIntScriptVar(shooter, GROUND_ATTACK_SPEED_WARNING) <= now)
        {
            sendSystemMessageTestingOnly(shooter, "Keep your ship moving faster than running speed to damage ground targets.");
            utils.setScriptVar(shooter, GROUND_ATTACK_SPEED_WARNING, now + 10);
        }
    }

    public static boolean checkShipToGroundSpeed(obj_id ship, obj_id shooter) throws InterruptedException
    {
        if (isShipToGroundSpeedAllowed(getShipCurrentSpeed(ship)))
        {
            return true;
        }
        warnShipToGroundSpeed(shooter);
        return false;
    }

    public static boolean canShipGunDamageGroundPlayer(obj_id ship, obj_id shooter, obj_id target) throws InterruptedException
    {
        if (!isPvpEnabled() || !isIdValid(ship) || !exists(ship) || !isAtmosphericShip(ship) || !space_utils.isPlayerControlledShip(ship))
        {
            return false;
        }
        if (!isIdValid(shooter) || !exists(shooter) || !isPlayer(shooter) || !isIdValid(target) || !exists(target) || !isPlayer(target))
        {
            return false;
        }
        if (isDead(target) || isIncapacitated(target) || shooter == target || isInvulnerable(target))
        {
            return false;
        }
        if (getDistance(ship, target) > GROUND_TO_AIR_RANGE || battlefield.getBattlefield(target) != null)
        {
            return false;
        }
        return isGroundShipOpponent(target, ship);
    }

    public static boolean canGroundMissileHitPlayer(obj_id ship, obj_id pilot, obj_id target) throws InterruptedException
    {
        // The native shot checks range from its fixed blast point. Ship gun range
        // and speed requirements do not apply to a missile already in flight.
        return isPvpEnabled() && isIdValid(ship) && exists(ship) && isAtmosphericShip(ship) &&
                space_utils.isPlayerControlledShip(ship) && isIdValid(pilot) && getPilotId(ship) == pilot &&
                isIdValid(target) && exists(target) && pilot != target && isPlayer(target) &&
                !isDead(target) && !isIncapacitated(target) && !isInvulnerable(target) &&
                battlefield.getBattlefield(target) == null && isGroundShipOpponent(target, ship);
    }

    public static float getGroundMissileLaunchDamage(obj_id ship, int weaponIndex, int missileType) throws InterruptedException
    {
        if ((missileType != 12 && missileType != 13) || weaponIndex < 0 ||
                weaponIndex > ship_chassis_slot_type.SCST_weapon_last - ship_chassis_slot_type.SCST_weapon_0)
        {
            return 0.0f;
        }
        int slot = ship_chassis_slot_type.SCST_weapon_0 + weaponIndex;
        if (!isShipSlotInstalled(ship, slot) || getShipWeaponAmmoType(ship, slot) != missileType)
        {
            return 0.0f;
        }
        // Roll once at launch using the fired weapon and its active overload.
        float efficiency = getShipComponentEfficiencyGeneral(ship, slot);
        float minimum = getShipWeaponDamageMinimum(ship, slot) * efficiency;
        float maximum = getShipWeaponDamageMaximum(ship, slot) * efficiency;
        if (!(maximum > 0.0f && minimum >= 0.0f && minimum <= maximum))
        {
            return 0.0f;
        }
        float modifier = getEnhancedSkillStatisticModifierUncapped(ship, "ship_weapon_damage") / 100.0f;
        return rand(minimum, maximum) * (1.0f + modifier);
    }

    public static int getGroundMissileImpactDamage(float distance, float launchDamage, float vsArmor)
    {
        if (!(distance >= 0.0f && distance < 32.0f && launchDamage > 0.0f && vsArmor > 0.0f))
        {
            return 0;
        }
        // The existing ship PvP reduction applies once. Only guns get the gun bonus.
        float damage = launchDamage * vsArmor * 0.5f * ((32.0f - distance) / 32.0f);
        return Float.isFinite(damage) ? Math.round(damage) : 0;
    }

    public static int getShipGunDamageAgainstGroundPlayer(obj_id ship, int weaponIndex) throws InterruptedException
    {
        int weaponSlot = weaponIndex + ship_chassis_slot_type.SCST_weapon_0;
        if (!isShipSlotInstalled(ship, weaponSlot))
        {
            return 0;
        }
        float minimum = getShipWeaponDamageMinimum(ship, weaponSlot);
        float maximum = getShipWeaponDamageMaximum(ship, weaponSlot);
        float efficiency = getShipComponentEfficiencyGeneral(ship, weaponSlot);
        float armorEffectiveness = getShipWeaponEffectivenessArmor(ship, weaponSlot);
        if (maximum <= 0.0f || efficiency <= 0.0f || armorEffectiveness <= 0.0f)
        {
            return 0;
        }
        float damage = rand(minimum * efficiency, maximum * efficiency);
        damage *= armorEffectiveness * 1.35f;
        damage *= 0.5f;
        damage *= 1.0f + ((float)getEnhancedSkillStatisticModifierUncapped(ship, "ship_weapon_damage") / 100.0f);
        return Math.max(1, Math.round(damage));
    }

    public static combat_engine.hit_result getGroundPlayerGunHit(obj_id target, int damage) throws InterruptedException
    {
        // The armor cache already includes worn armor and Energy expertise. Add live armor buffs once.
        dictionary special = armor.getCombatArmorSpecialProtections(target);
        float rating = armor.getCombatArmorGeneralProtection(target) + getEnhancedSkillStatisticModifier(target, "private_armor_bonus");
        if (special != null)
        {
            rating += special.getFloat("energy");
        }
        float protection = Math.max(0.0f, Math.min(1.0f, combat.convertProtectionToPercent(rating)));
        combat_engine.hit_result hit = new combat_engine.hit_result();
        hit.success = true;
        hit.damageType = DAMAGE_ENERGY;
        hit.rawDamage = damage;
        hit.blockedDamage = (int)(damage * protection);
        hit.damage = damage - hit.blockedDamage;
        return hit;
    }

    public static int getShipGunDamageAgainstGroundObject(obj_id ship, int slot) throws InterruptedException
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

    public static boolean isSupportedPobShip(obj_id ship) throws InterruptedException
    {
        if (!isPobEnabled() || !isIdValid(ship) || getGameObjectType(ship) != GOT_ship_fighter || !space_utils.isShipWithInterior(ship))
        {
            return false;
        }

        String chassis = getShipChassisType(ship);
        if (chassis == null || chassis.length() == 0)
        {
            return false;
        }

        for (String livePobChassis : LIVE_POB_CHASSIS)
        {
            if (livePobChassis.equals(chassis))
            {
                return true;
            }
        }
        return false;
    }

    public static boolean isSupportedAtmosphericShip(obj_id ship) throws InterruptedException
    {
        if (!isIdValid(ship) || getGameObjectType(ship) != GOT_ship_fighter)
        {
            return false;
        }
        return !space_utils.isShipWithInterior(ship) || isSupportedPobShip(ship);
    }

    public static boolean isPlanetEnabled(String planet) throws InterruptedException
    {
        String configuredPlanets = getConfigSetting(CONFIG_SECTION, CONFIG_PLANETS);
        if (configuredPlanets == null || configuredPlanets.length() == 0 || planet == null)
        {
            return false;
        }

        String[] planets = configuredPlanets.split(",");
        for (String enabledPlanet : planets)
        {
            if (planet.equalsIgnoreCase(enabledPlanet.trim()))
            {
                return true;
            }
        }
        return false;
    }

    public static boolean canLaunch(obj_id player, obj_id ship) throws InterruptedException
    {
        if (!isEnabled() || isSpaceScene() || !isInWorld(player))
        {
            return false;
        }
        if (!isPlanetEnabled(getCurrentSceneName()) || !isIdValid(ship) || getOwner(ship) != player)
        {
            return false;
        }
        if (isPobLandingInterlockActive(ship))
        {
            CustomerServiceLog("atmospheric_flight", "POB_LAUNCH_BLOCKED|PLAYER:" + player + "|SHIP:" + ship + "|READY_AT:" + getIntObjVar(ship, OBJVAR_POB_LANDING_READY_AT) + "|NOW:" + getGameTime());
            return false;
        }
        if (getTopMostContainer(ship) == ship || !isSupportedAtmosphericShip(ship))
        {
            return false;
        }

        return isStationaryForLaunch(player);
    }

    private static boolean isStationaryForLaunch(obj_id player) throws InterruptedException
    {
        int locomotion = getLocomotion(player);
        if (locomotion < 0 || locomotion == LOCOMOTION_WALKING || locomotion == LOCOMOTION_RUNNING)
        {
            return false;
        }

        // The swimming state also covers treading water.
        return getState(player, STATE_SWIMMING) != 1 || getMovementSpeed(player) == 0.0f;
    }

    private static boolean isPobLandingInterlockActive(obj_id ship) throws InterruptedException
    {
        if (!isIdValid(ship) || !hasObjVar(ship, OBJVAR_POB_LANDING_PENDING))
        {
            return false;
        }

        int readyAt = getIntObjVar(ship, OBJVAR_POB_LANDING_READY_AT);
        if (readyAt <= 0 || getGameTime() < readyAt)
        {
            return true;
        }

        obj_id shipControlDevice = getContainedBy(ship);
        if (isIdValid(shipControlDevice) && getObjIdObjVar(shipControlDevice, "ship") == ship)
        {
            clearPobLandingInterlock(shipControlDevice, ship, "EXPIRED_ON_LAUNCH_CHECK");
            return false;
        }
        return true;
    }

    public static boolean isAtmosphericShip(obj_id ship) throws InterruptedException
    {
        return isIdValid(ship) && hasObjVar(ship, OBJVAR_ACTIVE);
    }

    public static obj_id getActiveShipForPlayer(obj_id player) throws InterruptedException
    {
        obj_id ship = getPilotedShip(player);
        if (!isAtmosphericShip(ship))
        {
            ship = space_transition.getContainingShip(player);
        }
        return isAtmosphericShip(ship) ? ship : null;
    }

    public static boolean isValidAuthorityHandoff(obj_id player, obj_id ship) throws InterruptedException
    {
        if (!isEnabled() || isSpaceScene() || !isPlanetEnabled(getCurrentSceneName()))
        {
            return false;
        }
        if (!isAtmosphericShip(ship) || !isSupportedAtmosphericShip(ship))
        {
            return false;
        }

        obj_id owner = getOwner(ship);
        obj_id pilot = getPilotId(ship);
        if (!isIdValid(owner) || owner != pilot)
        {
            return false;
        }

        restorePvpStatus(ship);
        if (!space_utils.isShipWithInterior(ship))
        {
            return player == owner || (getContainedBy(player) == ship && space_utils.getGunnersInShip(ship).contains(player));
        }

        return player == owner || space_transition.getContainingShip(player) == ship;
    }

    public static void restorePvpStatus(obj_id ship) throws InterruptedException
    {
        if (isIdValid(ship) && isAtmosphericShip(ship) && space_utils.isPlayerControlledShip(ship))
        {
            space_transition.updatePVPStatus(ship);
        }
    }

    public static obj_id getActiveShipForControlDevice(obj_id player, obj_id shipControlDevice) throws InterruptedException
    {
        obj_id ship = getActiveShipForPlayer(player);
        if (!isIdValid(ship) || getObjIdObjVar(shipControlDevice, "ship") != ship)
        {
            return null;
        }
        return ship;
    }

    public static boolean launch(obj_id player, obj_id ship) throws InterruptedException
    {
        return launch(player, ship, null);
    }

    public static boolean launch(obj_id player, obj_id ship, obj_id[] requestedPassengers) throws InterruptedException
    {
        if (!canLaunch(player, ship))
        {
            sendSystemMessageTestingOnly(player, "Atmospheric flight is unavailable for this ship or location.");
            return false;
        }

        location unpackLocation = getWorldLocation(player);

        Vector passengers = getValidPobPassengers(player, ship, requestedPassengers);

        location launchLocation = new location(unpackLocation);
        launchLocation.cell = null;

        // Mark the ship active before unpacking it.  Unpack creates the ground
        // network observation volume, and nearby non-god clients must pass the
        // ship visibility check on that first volume entry.
        utils.removeScriptVar(ship, LANDING_DEADLINE);
        invasion_turret_combat.clearIncoming(ship);
        setObjVar(ship, OBJVAR_ACTIVE, 1);
        if (!space_transition.unpackShipForPlayer(player, ship, unpackLocation))
        {
            removeObjVar(ship, OBJVAR_ACTIVE);
            sendSystemMessageTestingOnly(player, "Unable to launch the ship into atmospheric flight.");
            return false;
        }

        restorePvpStatus(ship);
        launchLocation.y += Math.max(getLaunchAltitude(), getObjectCollisionRadius(ship));
        setLocation(ship, launchLocation);
        boardPobPassengers(player, ship, passengers, unpackLocation, launchLocation);
        // A reply from an earlier flight of the same hull must not board it again.
        utils.setScriptVar(ship, FLIGHT_SEQUENCE, utils.getIntScriptVar(ship, FLIGHT_SEQUENCE) + 1);
        CustomerServiceLog("atmospheric_flight", "LAUNCH|PLAYER:" + player + "|SHIP:" + ship + "|PASSENGERS:" + passengers.size() + "|LOCATION:" + launchLocation);
        return true;
    }

    private static Vector getValidPobPassengers(obj_id player, obj_id ship, obj_id[] requestedPassengers) throws InterruptedException
    {
        Vector accepted = new Vector();
        if (!space_utils.isShipWithInterior(ship) || requestedPassengers == null || requestedPassengers.length == 0)
        {
            return accepted;
        }

        obj_id group = getGroupObject(player);
        obj_id[] groupMembers = isIdValid(group) ? getGroupMemberIds(group) : null;
        Vector startLocations = space_transition.getShipStartLocations(ship);
        int interiorStartLocationCount = getInteriorStartLocationCount(startLocations);
        if (!isIdValid(group) || groupMembers == null || groupMembers.length == 0 || interiorStartLocationCount == 0)
        {
            LOG("atmospheric_flight", "POB_PASSENGER_VALIDATION|PILOT:" + player + "|SHIP:" + ship + "|REQUESTED:" + requestedPassengers.length + "|ACCEPTED:0|REASON:NO_GROUP_OR_INTERIOR_START");
            return accepted;
        }

        for (obj_id passenger : requestedPassengers)
        {
            if (accepted.size() >= interiorStartLocationCount)
            {
                break;
            }
            if (!isIdValid(passenger) || passenger == player || accepted.contains(passenger))
            {
                logPobPassengerRejected(player, passenger, ship, "INVALID_OR_DUPLICATE");
                continue;
            }
            if (utils.getElementPositionInArray(groupMembers, passenger) < 0)
            {
                logPobPassengerRejected(player, passenger, ship, "NOT_IN_PILOT_GROUP");
                continue;
            }
            if (!isPlayerActive(passenger))
            {
                logPobPassengerRejected(player, passenger, ship, "NOT_ACTIVE");
                continue;
            }
            if (!features.isSpaceEdition(passenger))
            {
                logPobPassengerRejected(player, passenger, ship, "NO_SPACE_EXPANSION");
                continue;
            }
            if (!isStationaryForLaunch(passenger))
            {
                logPobPassengerRejected(player, passenger, ship, "NOT_STATIONARY");
                continue;
            }
            accepted.add(passenger);
        }
        LOG("atmospheric_flight", "POB_PASSENGER_VALIDATION|PILOT:" + player + "|SHIP:" + ship + "|REQUESTED:" + requestedPassengers.length + "|ACCEPTED:" + accepted.size());
        return accepted;
    }

    private static int getInteriorStartLocationCount(Vector startLocations) throws InterruptedException
    {
        if (startLocations == null)
        {
            return 0;
        }

        int count = 0;
        for (Object startLocationEntry : startLocations)
        {
            location startLocation = (location)startLocationEntry;
            if (startLocation != null && isIdValid(startLocation.cell))
            {
                ++count;
            }
        }
        return count;
    }

    private static void logPobPassengerRejected(obj_id player, obj_id passenger, obj_id ship, String reason) throws InterruptedException
    {
        String record = "POB_PASSENGER_REJECTED|PILOT:" + player + "|PASSENGER:" + passenger + "|SHIP:" + ship + "|REASON:" + reason;
        CustomerServiceLog("atmospheric_flight", record);
        LOG("atmospheric_flight", record);
    }

    private static void boardPobPassengers(obj_id player, obj_id ship, Vector passengers, location groundLocation, location launchLocation) throws InterruptedException
    {
        if (passengers == null || passengers.size() == 0)
        {
            return;
        }

        Vector startLocations = space_transition.getShipStartLocations(ship);
        if (startLocations == null || startLocations.size() == 0)
        {
            return;
        }

        int passengerIndex = 0;
        for (int startLocationIndex = 0; startLocationIndex < startLocations.size() && passengerIndex < passengers.size(); ++startLocationIndex)
        {
            location destination = (location)startLocations.get(startLocationIndex);
            if (destination == null || !isIdValid(destination.cell))
            {
                continue;
            }

            obj_id passenger = (obj_id)passengers.get(passengerIndex++);
            int launchStartIndex = startLocationIndex + 1;
            space_transition.setLaunchInfo(passenger, ship, launchStartIndex, groundLocation);
            warpPlayer(passenger, launchLocation.area, launchLocation.x, launchLocation.y, launchLocation.z, destination.cell, destination.x, destination.y, destination.z, null, false);
            CustomerServiceLog("atmospheric_flight", "POB_PASSENGER_WARP_REQUESTED|PILOT:" + player + "|PASSENGER:" + passenger + "|SHIP:" + ship + "|START_INDEX:" + launchStartIndex);
            LOG("atmospheric_flight", "POB_PASSENGER_WARP_REQUESTED|PILOT:" + player + "|PASSENGER:" + passenger + "|SHIP:" + ship + "|START_INDEX:" + launchStartIndex);
        }
    }

    private static final double CREW_INVITATION_RANGE = 64.0;
    private static final String INVITATION = "atmosphericFlight.invitation";
    private static final String FLIGHT_SEQUENCE = "atmosphericFlight.flightSequence";

    // Resolve the same eligibility at offer and acceptance. Save only the accepted ground position.
    private static location eligibleCrewLocation(obj_id pilot, obj_id ship, obj_id guest) throws InterruptedException
    {
        if (!isEnabled() || isSpaceScene() || !isPlanetEnabled(getCurrentSceneName()) ||
                !isIdValid(pilot) || !isIdValid(ship) || !isIdValid(guest) || guest == pilot ||
                !ship.isAuthoritative() || !guest.isAuthoritative() || !pilot.isAuthoritative() ||
                !isAtmosphericShip(ship) || !isSupportedAtmosphericShip(ship) ||
                getOwner(ship) != pilot || getPilotId(ship) != pilot || !isPlayerActive(pilot) ||
                utils.hasScriptVar(ship, LANDING_DEADLINE) || hasObjVar(ship, OBJVAR_POB_LANDING_PENDING) ||
                hasObjVar(ship, OBJVAR_SPACE_TRANSITION_PENDING) || hasObjVar(ship, OBJVAR_DESTRUCTION_PENDING))
        {
            return null;
        }
        if (!isPlayer(guest) || !isPlayerActive(guest) || !features.isSpaceEdition(guest) ||
                !isInWorld(guest) || !isInWorldCell(guest) || isIdValid(getContainedBy(guest)) ||
                isDead(guest) || isIncapacitated(guest) || !isStationaryForLaunch(guest))
        {
            return null;
        }
        obj_id group = getGroupObject(pilot);
        obj_id[] members = isIdValid(group) ? getGroupMemberIds(group) : null;
        if (members == null || utils.getElementPositionInArray(members, guest) < 0)
        {
            return null;
        }
        location ground = getWorldLocation(guest);
        location flight = getWorldLocation(ship);
        if (ground == null || flight == null || !getCurrentSceneName().equals(ground.area) || !ground.area.equals(flight.area))
        {
            return null;
        }
        // World positions include the ship's altitude. Compare before rounding to a float.
        double dx = (double)flight.x - ground.x;
        double dy = (double)flight.y - ground.y;
        double dz = (double)flight.z - ground.z;
        return dx * dx + dy * dy + dz * dz <= CREW_INVITATION_RANGE * CREW_INVITATION_RANGE ? ground : null;
    }

    // Start locations already filter uninstalled weapons. Re-read on acceptance, without reserving a seat on offer.
    private static int freeCrewStart(obj_id ship, obj_id pilot, Vector starts) throws InterruptedException
    {
        if (starts == null || starts.isEmpty())
        {
            return -1;
        }
        boolean interior = space_utils.isShipWithInterior(ship);
        boolean[] occupied = new boolean[starts.size()];
        if (interior)
        {
            Vector crew = space_transition.getContainedPlayers(ship);
            if (crew == null || !crew.contains(pilot) || crew.size() - 1 >= getInteriorStartLocationCount(starts))
            {
                return -1;
            }
            for (Object entry : crew)
            {
                obj_id member = (obj_id)entry;
                if (member != pilot)
                {
                    int index = getIntObjVar(member, "space.launch.startIndex") - 1;
                    if (index >= 0 && index < occupied.length)
                    {
                        occupied[index] = true;
                    }
                }
            }
        }
        for (int i = 0; i < starts.size(); i++)
        {
            location start = (location)starts.get(i);
            if (start == null || occupied[i])
            {
                continue;
            }
            if (interior)
            {
                if (isIdValid(start.cell))
                {
                    return i;
                }
            }
            else if (!isIdValid(start.cell))
            {
                int weapon = utils.getElementPositionInArray(space_utils.SHIP_GUNNER_SLOT_NAMES, start.area);
                if (weapon >= 0 && !isShipComponentDisabled(ship, ship_chassis_slot_type.SCST_weapon_0 + weapon) &&
                        !isIdValid(getObjectInSlot(ship, start.area)))
                {
                    return i;
                }
            }
        }
        return -1;
    }

    public static void inviteCrew(obj_id pilot, obj_id guest) throws InterruptedException
    {
        obj_id ship = getActiveShipForPlayer(pilot);
        if (eligibleCrewLocation(pilot, ship, guest) == null ||
                freeCrewStart(ship, pilot, space_transition.getShipStartLocations(ship)) < 0)
        {
            sendSystemMessage(pilot, "Unable to invite that player aboard.", null);
            return;
        }
        dictionary old = utils.getDictionaryLocalVar(guest, INVITATION);
        if (old != null)
        {
            utils.removeLocalVar(guest, INVITATION);
            forceCloseSUIPage(old.getInt("pageId"));
        }
        String role = space_utils.isShipWithInterior(ship) ? "passenger" : "gunner";
        int page = sui.msgbox(guest, guest, getName(pilot) + " invites you aboard as a " + role + ". Accept?",
                sui.YES_NO, "Ship invitation", sui.MSG_QUESTION, "onAtmosphericShipInvitation");
        if (page >= 0)
        {
            dictionary offer = new dictionary();
            offer.put("pageId", page);
            offer.put("pilot", pilot);
            offer.put("ship", ship);
            offer.put("flight", utils.getIntScriptVar(ship, FLIGHT_SEQUENCE));
            utils.setLocalVar(guest, INVITATION, offer);
        }
    }

    public static void answerCrewInvitation(obj_id guest, dictionary params) throws InterruptedException
    {
        dictionary offer = utils.getDictionaryLocalVar(guest, INVITATION);
        if (offer == null || params == null || sui.getPlayerId(params) != guest ||
                !params.containsKey("pageId") ||
                params.getInt("pageId") != offer.getInt("pageId"))
        {
            return;
        }
        utils.removeLocalVar(guest, INVITATION);
        if (sui.getIntButtonPressed(params) != sui.BP_OK)
        {
            return;
        }
        obj_id pilot = offer.getObjId("pilot");
        obj_id ship = offer.getObjId("ship");
        location ground = eligibleCrewLocation(pilot, ship, guest);
        if (ground != null && utils.getIntScriptVar(ship, FLIGHT_SEQUENCE) == offer.getInt("flight"))
        {
            Vector starts = space_transition.getShipStartLocations(ship);
            int index = freeCrewStart(ship, pilot, starts);
            if (index >= 0)
            {
                location start = (location)starts.get(index);
                if (isIdValid(start.cell) ? setLocation(guest, start) : equip(guest, ship, start.area))
                {
                    space_transition.setLaunchInfo(guest, ship, index + 1, ground);
                    return;
                }
            }
        }
        sendSystemMessage(guest, "Unable to board that ship.", null);
    }

    private static void cancelPendingDeclaration(obj_id ship) throws InterruptedException
    {
        if (utils.hasScriptVar(ship, "space.goOvert"))
        {
            utils.removeScriptVar(ship, "space.goOvert");
            utils.removeScriptVar(ship, "space.goOvertCounter");
            utils.removeScriptVar(ship, "space.goOvertStartTime");
            if (!hasObjVar(ship, "spaceFaction.overt"))
            {
                pvpPrepareToBeNeutral(ship);
            }
        }
    }

    public static boolean inRestussPvpAirspace(obj_id ship) throws InterruptedException
    {
        if (!"rori".equals(getCurrentSceneName()) || !isAtmosphericShip(ship))
        {
            return false;
        }
        // The stage controller creates and removes this region. Its footprint is horizontal.
        region[] regions = getRegionsAtPoint(getLocation(ship));
        if (regions != null)
        {
            for (region area : regions)
            {
                if (area != null && restuss_event.PVP_REGION_NAME.equals(area.getName()))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean canLandInRestuss(obj_id player, obj_id ship) throws InterruptedException
    {
        if (!inRestussPvpAirspace(ship))
        {
            return true;
        }
        int faction = pvpGetAlignedFaction(player);
        if ((faction != FACTION_REBEL_HASH && faction != FACTION_IMPERIAL_HASH) || pvpGetType(player) != PVPTYPE_DECLARED ||
                pvpGetType(ship) != PVPTYPE_DECLARED || !hasObjVar(ship, "spaceFaction.overt") ||
                !hasObjVar(ship, "spaceFaction.FactionOverride") || getIntObjVar(ship, "spaceFaction.FactionOverride") != faction)
        {
            sendSystemMessage(player, "Landing in Restuss requires you and your ship to be Special Forces for the same faction.", null);
            return false;
        }
        location pos = getLocation(ship);
        float height = pos.y - getHeightAtLocation(pos.x, pos.z);
        if (height >= 0.0f && height <= 150.0f)
        {
            return true;
        }
        sendSystemMessage(player, "You must be within 150 meters of the terrain to land in Restuss.", null);
        return false;
    }

    public static boolean land(obj_id player) throws InterruptedException
    {
        return land(player, getActiveShipForPlayer(player));
    }

    public static boolean land(obj_id player, obj_id ship) throws InterruptedException
    {
        if (!canLandInRestuss(player, ship))
        {
            return false;
        }
        if (!isAtmosphericShip(ship) || getOwner(ship) != player || getPilotId(ship) != player)
        {
            return landImmediately(player, ship);
        }
        boolean countdownPending = utils.hasScriptVar(ship, LANDING_DEADLINE) &&
                utils.getIntScriptVar(ship, LANDING_DEADLINE) >= getGameTime();
        // A repeat request after a gunner boards must not skip an existing POB countdown.
        boolean pobCountdownPending = countdownPending && space_utils.isShipWithInterior(ship);
        if (!pobCountdownPending && !space_utils.getGunnersInShip(ship).isEmpty())
        {
            return landImmediately(player, ship);
        }
        if (hasObjVar(ship, OBJVAR_DESTRUCTION_PENDING) || countdownPending)
        {
            return false;
        }

        // A new request must not inherit queued messages from a previous flight of the same ship.
        int sequence = utils.getIntScriptVar(ship, LANDING_SEQUENCE) + 1;
        utils.setScriptVar(ship, LANDING_SEQUENCE, sequence);
        utils.setScriptVar(ship, LANDING_DEADLINE, getGameTime() + 5);
        dictionary countdown = new dictionary();
        countdown.put("ship", ship);
        countdown.put("sequence", sequence);
        for (int remaining = 3; remaining >= 0; --remaining)
        {
            countdown.put("remaining", remaining);
            if (!messageTo(player, "atmosphericLandingCountdown", countdown, 5 - remaining, false))
            {
                utils.removeScriptVar(ship, LANDING_DEADLINE);
                return false;
            }
        }
        sendSystemMessage(player, "You will land in 5 seconds. Please remain still.", null);
        return true;
    }

    public static void updateLanding(obj_id player, dictionary countdown) throws InterruptedException
    {
        obj_id ship = countdown.getObjId("ship");
        if (!isAtmosphericShip(ship) || getPilotId(ship) != player || getOwner(ship) != player ||
                hasObjVar(ship, OBJVAR_DESTRUCTION_PENDING) || !utils.hasScriptVar(ship, LANDING_DEADLINE) ||
                utils.getIntScriptVar(ship, LANDING_SEQUENCE) != countdown.getInt("sequence"))
        {
            return;
        }
        int remaining = countdown.getInt("remaining");
        if (remaining > 0)
        {
            sendSystemMessage(player, "You will land in " + remaining + " seconds. Please remain still.", null);
            return;
        }
        obj_id device = getObjIdObjVar(ship, "shipControlDevice");
        // Recheck position and declaration after the countdown. Keep logout cleanup separate.
        if (!canLandInRestuss(player, ship))
        {
            utils.removeScriptVar(ship, LANDING_DEADLINE);
            return;
        }
        if (landImmediately(player, ship) && isIdValid(device))
        {
            sendDirtyObjectMenuNotification(device);
        }
    }

    public static boolean landImmediately(obj_id player, obj_id ship) throws InterruptedException
    {
        if (!isAtmosphericShip(ship) || getOwner(ship) != player || getPilotId(ship) != player)
        {
            sendSystemMessageTestingOnly(player, "You are not piloting your ship in atmospheric flight.");
            return false;
        }

        utils.removeScriptVar(ship, LANDING_DEADLINE);
        location landingLocation = getLocation(ship);
        landingLocation.cell = null;
        landingLocation.y = getHeightAtLocation(landingLocation.x, landingLocation.z);

        if (space_utils.isShipWithInterior(ship))
        {
            if (!beginPobLanding(player, ship, landingLocation))
            {
                return false;
            }
            cancelPendingDeclaration(ship);
            return true;
        }

        setLocation(ship, landingLocation);
        removeObjVar(ship, OBJVAR_ACTIVE);
        cancelPendingDeclaration(ship);
        CustomerServiceLog("atmospheric_flight", "LAND|PLAYER:" + player + "|SHIP:" + ship + "|LOCATION:" + landingLocation);
        space_transition.packShip(ship);
        return true;
    }

    private static boolean beginPobLanding(obj_id player, obj_id ship, location landingLocation) throws InterruptedException
    {
        obj_id shipControlDevice = space_transition.findEmptyShipControlDeviceForShip(player, ship);
        if (!isIdValid(shipControlDevice) || getObjIdObjVar(shipControlDevice, "ship") != ship)
        {
            sendSystemMessageTestingOnly(player, "Unable to locate the ship control device for POB landing.");
            CustomerServiceLog("atmospheric_flight", "POB_LAND_ABORTED|PLAYER:" + player + "|SHIP:" + ship + "|REASON:INVALID_CONTROL_DEVICE");
            return false;
        }

        dictionary completion = new dictionary();
        completion.put("ship", ship);
        setObjVar(ship, OBJVAR_POB_LANDING_PENDING, 1);
        setObjVar(ship, OBJVAR_POB_LANDING_READY_AT, getGameTime() + (int)(POB_LANDING_PACK_DELAY + POB_LANDING_RELAUNCH_DELAY));
        if (!messageTo(shipControlDevice, "completeAtmosphericPobLanding", completion, POB_LANDING_PACK_DELAY, false))
        {
            removeObjVar(ship, OBJVAR_POB_LANDING_PENDING);
            removeObjVar(ship, OBJVAR_POB_LANDING_READY_AT);
            sendSystemMessageTestingOnly(player, "Unable to schedule POB landing completion.");
            CustomerServiceLog("atmospheric_flight", "POB_LAND_ABORTED|PLAYER:" + player + "|SHIP:" + ship + "|REASON:COMPLETION_NOT_QUEUED");
            return false;
        }

        setLocation(ship, landingLocation);
        removeObjVar(ship, OBJVAR_ACTIVE);

        obj_id pilot = getPilotId(ship);
        disembarkPlayers(ship, pilot, landingLocation);

        CustomerServiceLog("atmospheric_flight", "POB_LAND_DISEMBARKED|PLAYER:" + player + "|SHIP:" + ship + "|SCD:" + shipControlDevice + "|LOCATION:" + landingLocation);
        return true;
    }

    private static void disembarkPlayers(obj_id ship, obj_id pilot, location landingLocation) throws InterruptedException
    {
        Vector players = space_transition.getContainedPlayers(ship);
        if (players != null)
        {
            for (Object playerEntry : players)
            {
                obj_id containedPlayer = (obj_id)playerEntry;
                setState(containedPlayer, STATE_SITTING_ON_CHAIR, false);
                int posture = getPosture(containedPlayer);
                if (posture == POSTURE_SITTING || posture == POSTURE_PRONE)
                {
                    setPostureClientImmediate(containedPlayer, POSTURE_UPRIGHT);
                }
                space_transition.revokeDroidCommands(containedPlayer);
                if (containedPlayer == pilot)
                {
                    unpilotShip(pilot);
                }
                setLocation(containedPlayer, landingLocation);
            }
        }
    }

    private static boolean isSingleSeatFighter(obj_id ship) throws InterruptedException
    {
        // Check the chassis template even when a multi-seat fighter has no turret installed.
        return getGameObjectType(ship) == GOT_ship_fighter && !space_utils.isShipWithInterior(ship) &&
                dataTableSearchColumnForString(getTemplateName(ship), space_transition.COLUMN_TEMPLATE,
                        space_transition.DATATABLE_SHIP_START_LOCATIONS) < 0 && space_utils.getGunnersInShip(ship).isEmpty();
    }

    public static boolean canEjectFighter(obj_id player, obj_id ship) throws InterruptedException
    {
        return !isSpaceScene() && isAtmosphericShip(ship) && getOwner(ship) == player && getPilotId(ship) == player &&
                !hasObjVar(ship, OBJVAR_DESTRUCTION_PENDING) && !hasObjVar(ship, OBJVAR_SPACE_TRANSITION_PENDING) &&
                !space_combat.hasDeathFlags(ship) && getShipCurrentChassisHitPoints(ship) > 0 && isSingleSeatFighter(ship);
    }

    public static boolean ejectFighter(obj_id player, obj_id ship) throws InterruptedException
    {
        if (!canEjectFighter(player, ship))
        {
            return false;
        }
        guild_space_pvp.onRecovery(player);
        space_combat.strikeBomberCleanup(player);
        // The immediate packing path already projects the current X/Z onto terrain and cancels a landing.
        return landImmediately(player, ship);
    }

    public static void markDestructionRecovery(obj_id ship) throws InterruptedException
    {
        if (isSpaceScene() || !isAtmosphericShip(ship))
        {
            return;
        }

        obj_id pilot = getPilotId(ship);
        location crashLocation = getLocation(ship);
        crashLocation.cell = null;
        crashLocation.y = getHeightAtLocation(crashLocation.x, crashLocation.z);

        setObjVar(ship, OBJVAR_DESTRUCTION_PENDING, 1);
        setObjVar(ship, OBJVAR_DESTRUCTION_GROUND_LOCATION, crashLocation);
        if (isIdValid(pilot))
        {
            setObjVar(ship, OBJVAR_DESTRUCTION_PILOT, pilot);
        }
        CustomerServiceLog("atmospheric_flight", "DESTRUCTION_MARKED|SHIP:" + ship + "|PILOT:" + pilot + "|LOCATION:" + crashLocation);
    }

    public static boolean handleDestruction(obj_id ship) throws InterruptedException
    {
        if (isSpaceScene() || (!isAtmosphericShip(ship) && !hasObjVar(ship, OBJVAR_DESTRUCTION_PENDING)))
        {
            return false;
        }

        if (!hasObjVar(ship, OBJVAR_DESTRUCTION_PENDING))
        {
            markDestructionRecovery(ship);
        }

        obj_id pilot = getObjIdObjVar(ship, OBJVAR_DESTRUCTION_PILOT);
        if (!isIdValid(pilot))
        {
            pilot = getPilotId(ship);
        }
        if (!isIdValid(pilot))
        {
            pilot = getOwner(ship);
        }

        location crashLocation = getLocationObjVar(ship, OBJVAR_DESTRUCTION_GROUND_LOCATION);
        if (crashLocation == null)
        {
            crashLocation = getLocation(ship);
            crashLocation.cell = null;
            crashLocation.y = getHeightAtLocation(crashLocation.x, crashLocation.z);
            setObjVar(ship, OBJVAR_DESTRUCTION_GROUND_LOCATION, crashLocation);
        }

        if (isSingleSeatFighter(ship) && isIdValid(pilot) && getObjIdObjVar(ship, OBJVAR_DESTRUCTION_PILOT) == pilot)
        {
            dictionary center = cloninglib.getNearestCloningCenter(pilot, crashLocation);
            recoverDestroyedShip(ship, pilot, crashLocation, "SINGLE_SEAT", true);
            if (center != null)
            {
                location facility = center.getLocation("facilityLoc");
                location spawn = center.getLocation("spawnLoc");
                if (spawn != null && !isIdValid(spawn.cell))
                {
                    facility = spawn;
                }
                pclib.sendToAnyLocation(pilot, facility, spawn);
            }
            else
            {
                // A missing registry must not send the pilot into space or leave them in the wreck.
                map_location marker = planetary_map.findClosestLocation(crashLocation, "cloningfacility", "");
                if (marker != null)
                {
                    location ground = new location(marker.getX(), 0, marker.getY(), crashLocation.area);
                    ground.y = getHeightAtLocation(ground.x, ground.z);
                    pclib.sendToAnyLocation(pilot, ground, null);
                }
                else
                {
                    CustomerServiceLog("atmospheric_flight", "NO_CLONING_CENTER|PILOT:" + pilot + "|LOCATION:" + crashLocation);
                }
            }
            return true;
        }

        String destinationScene = getMatchingSpaceScene(crashLocation.area);
        if (!isIdValid(pilot) || destinationScene == null)
        {
            emergencyDestructionRecovery(ship, pilot, crashLocation, "NO_PILOT_OR_DESTINATION");
            return true;
        }

        dictionary verification = new dictionary();
        verification.put("ship", ship);
        verification.put("spaceScene", destinationScene);
        setObjVar(ship, OBJVAR_DESTRUCTION_SPACE_SCENE, destinationScene);
        removeObjVar(ship, OBJVAR_ACTIVE);
        removeObjVar(ship, OBJVAR_SPACE_TRANSITION_PENDING);

        if (!messageTo(pilot, "verifyAtmosphericDestructionRecovery", verification, DESTRUCTION_VERIFY_DELAY, false))
        {
            emergencyDestructionRecovery(ship, pilot, crashLocation, "VERIFY_NOT_QUEUED");
            return true;
        }

        CustomerServiceLog("atmospheric_flight", "DESTRUCTION_SPACE_TRANSFER_BEGIN|SHIP:" + ship + "|PILOT:" + pilot + "|FROM:" + crashLocation.area + "|TO:" + destinationScene);
        hyperspacePlayerToLocation(pilot, destinationScene, 0.0f, 0.0f, 0.0f, null, 0.0f, 0.0f, 0.0f, null, false);
        return true;
    }

    public static void verifyDestructionRecovery(obj_id player, obj_id ship, String expectedSpaceScene) throws InterruptedException
    {
        if (!isIdValid(ship) || !hasObjVar(ship, OBJVAR_DESTRUCTION_PENDING))
        {
            return;
        }

        if (isSpaceScene() && expectedSpaceScene != null && expectedSpaceScene.equals(getCurrentSceneName()))
        {
            CustomerServiceLog("atmospheric_flight", "DESTRUCTION_SPACE_TRANSFER_COMPLETE|SHIP:" + ship + "|PILOT:" + player + "|SCENE:" + getCurrentSceneName() + "|LOCATION:" + getLocation(ship));
            clearDestructionRecovery(ship);
            space_combat.killSpacePlayer(ship);
            return;
        }

        location crashLocation = getLocationObjVar(ship, OBJVAR_DESTRUCTION_GROUND_LOCATION);
        if (crashLocation == null)
        {
            crashLocation = getLocation(ship);
            crashLocation.cell = null;
            if (!isSpaceScene())
            {
                crashLocation.y = getHeightAtLocation(crashLocation.x, crashLocation.z);
            }
        }
        emergencyDestructionRecovery(ship, player, crashLocation, "SPACE_TRANSFER_TIMEOUT");
    }

    private static void emergencyDestructionRecovery(obj_id ship, obj_id pilot, location crashLocation, String reason) throws InterruptedException
    {
        recoverDestroyedShip(ship, pilot, crashLocation, reason, false);
    }

    private static void recoverDestroyedShip(obj_id ship, obj_id pilot, location crashLocation, String reason, boolean singleSeat) throws InterruptedException
    {
        obj_id owner = getOwner(ship);

        Vector players = space_utils.getPlayersInShip(ship);
        if (players != null)
        {
            for (Object playerEntry : players)
            {
                obj_id containedPlayer = (obj_id)playerEntry;
                groundquests.sendSignal(containedPlayer, "smugglerEnemyIncap");
                if (!singleSeat)
                {
                    sendSystemMessage(containedPlayer, new string_id("space/space_interaction", "your_ship_esploded"));
                }
                CustomerServiceLog("space_death", "Wounding " + containedPlayer + " because atmospheric ship " + ship + " exploded", containedPlayer);
                healing.healClone(containedPlayer, false);
            }
        }

        if (utils.hasScriptVar(ship, "intEjecting"))
        {
            utils.removeScriptVar(ship, "intEjecting");
        }
        if (hasObjVar(ship, "intAlarmsOn"))
        {
            space_crafting.turnOnInteriorAlarms(ship);
        }
        space_crafting.fixAllPlasmaConduits(ship);
        space_combat.clearHyperspace(ship);
        ship_ai.unitRemoveFromAllAttackTargetLists(ship);
        ship_ai.unitSetAutoAggroImmune(ship, true);
        space_pilot_command.allPurposeShipComponentReset(ship);
        space_transition.clearOvertStatus(ship);
        if (utils.hasScriptVar(ship, "intPVPKill"))
        {
            space_crafting.repairDamageToPercentage(pilot, ship, 1.0f);
        }
        space_combat.clearDeathFlags(ship);
        clearCondition(ship, CONDITION_EJECT);
        clearDestructionRecovery(ship);

        if (space_utils.isShipWithInterior(ship))
        {
            if (beginPobLanding(owner, ship, crashLocation))
            {
                CustomerServiceLog("atmospheric_flight", "DESTROYED_POB_RECOVERY|OWNER:" + owner + "|SHIP:" + ship + "|LOCATION:" + crashLocation);
                return;
            }

            // Destruction recovery must never strand a crew just because the
            // normal delayed POB packing interlock could not be established.
            setLocation(ship, crashLocation);
            removeObjVar(ship, OBJVAR_ACTIVE);
            disembarkPlayers(ship, pilot, crashLocation);
            space_transition.packShip(ship);
            CustomerServiceLog("atmospheric_flight", "DESTROYED_POB_EMERGENCY_RECOVERY|OWNER:" + owner + "|SHIP:" + ship + "|LOCATION:" + crashLocation);
            return;
        }

        setLocation(ship, crashLocation);
        removeObjVar(ship, OBJVAR_ACTIVE);
        if (singleSeat)
        {
            utils.removeScriptVar(ship, LANDING_DEADLINE);
            cancelPendingDeclaration(ship);
        }
        CustomerServiceLog("atmospheric_flight", (singleSeat ? "DESTROYED_FIGHTER_RECOVERY" : "DESTROYED_FIGHTER_EMERGENCY_RECOVERY") +
                "|OWNER:" + owner + "|SHIP:" + ship + "|LOCATION:" + crashLocation + "|REASON:" + reason);
        space_transition.packShip(ship);
    }

    private static void clearDestructionRecovery(obj_id ship) throws InterruptedException
    {
        removeObjVar(ship, OBJVAR_ACTIVE);
        removeObjVar(ship, OBJVAR_SPACE_TRANSITION_PENDING);
        removeObjVar(ship, OBJVAR_DESTRUCTION_PENDING);
        removeObjVar(ship, OBJVAR_DESTRUCTION_PILOT);
        removeObjVar(ship, OBJVAR_DESTRUCTION_GROUND_LOCATION);
        removeObjVar(ship, OBJVAR_DESTRUCTION_SPACE_SCENE);
    }

    private static String getMatchingSpaceScene(String groundScene) throws InterruptedException
    {
        if ("corellia".equals(groundScene) || "talus".equals(groundScene))
        {
            return "space_corellia";
        }
        if ("naboo".equals(groundScene) || "rori".equals(groundScene))
        {
            return "space_naboo";
        }
        if ("tatooine".equals(groundScene))
        {
            return "space_tatooine";
        }
        if ("dantooine".equals(groundScene))
        {
            return "space_dantooine";
        }
        if ("dathomir".equals(groundScene))
        {
            return "space_dathomir";
        }
        if ("endor".equals(groundScene))
        {
            return "space_endor";
        }
        if ("lok".equals(groundScene))
        {
            return "space_lok";
        }
        if ("yavin4".equals(groundScene))
        {
            return "space_yavin4";
        }
        return null;
    }

    public static void completePobLanding(obj_id shipControlDevice, obj_id ship) throws InterruptedException
    {
        if (!isIdValid(ship) || !hasObjVar(ship, OBJVAR_POB_LANDING_PENDING))
        {
            return;
        }

        obj_id owner = getOwner(ship);
        if (!isIdValid(shipControlDevice) || getObjIdObjVar(shipControlDevice, "ship") != ship || getTopMostContainer(ship) != ship || isSpaceScene())
        {
            removeObjVar(ship, OBJVAR_POB_LANDING_PENDING);
            removeObjVar(ship, OBJVAR_POB_LANDING_READY_AT);
            CustomerServiceLog("atmospheric_flight", "POB_LAND_PACK_ABORTED|OWNER:" + owner + "|SHIP:" + ship + "|SCD:" + shipControlDevice + "|REASON:INVALID_COMPLETION_STATE");
            return;
        }

        Vector players = space_transition.getContainedPlayers(ship);
        if (players != null && players.size() > 0)
        {
            removeObjVar(ship, OBJVAR_POB_LANDING_PENDING);
            removeObjVar(ship, OBJVAR_POB_LANDING_READY_AT);
            CustomerServiceLog("atmospheric_flight", "POB_LAND_PACK_ABORTED|OWNER:" + owner + "|SHIP:" + ship + "|SCD:" + shipControlDevice + "|REASON:PLAYERS_REMAIN|COUNT:" + players.size());
            return;
        }

        setObjVar(ship, OBJVAR_POB_LANDING_READY_AT, getGameTime() + (int)POB_LANDING_RELAUNCH_DELAY);
        space_transition.packShip(ship);
        if (!isIdValid(ship) || getContainedBy(ship) != shipControlDevice)
        {
            CustomerServiceLog("atmospheric_flight", "POB_LAND_PACK_ABORTED|OWNER:" + owner + "|SHIP:" + ship + "|SCD:" + shipControlDevice + "|REASON:PACK_FAILED");
            return;
        }

        dictionary completion = new dictionary();
        completion.put("ship", ship);
        boolean queued = messageTo(shipControlDevice, "completeAtmosphericPobLandingInterlock", completion, POB_LANDING_RELAUNCH_DELAY, false);
        CustomerServiceLog("atmospheric_flight", "POB_LAND_PACKED|OWNER:" + owner + "|SHIP:" + ship + "|SCD:" + shipControlDevice + "|READY_AT:" + getIntObjVar(ship, OBJVAR_POB_LANDING_READY_AT) + "|INTERLOCK_QUEUED:" + queued);
    }

    public static void completePobLandingInterlock(obj_id shipControlDevice, obj_id ship) throws InterruptedException
    {
        if (!isIdValid(ship) || !hasObjVar(ship, OBJVAR_POB_LANDING_PENDING))
        {
            return;
        }

        int remaining = getIntObjVar(ship, OBJVAR_POB_LANDING_READY_AT) - getGameTime();
        if (remaining > 0)
        {
            dictionary completion = new dictionary();
            completion.put("ship", ship);
            messageTo(shipControlDevice, "completeAtmosphericPobLandingInterlock", completion, (float)remaining, false);
            return;
        }

        if (isIdValid(shipControlDevice) && getContainedBy(ship) == shipControlDevice && getObjIdObjVar(shipControlDevice, "ship") == ship)
        {
            clearPobLandingInterlock(shipControlDevice, ship, "TIMER_COMPLETE");
        }
        else
        {
            CustomerServiceLog("atmospheric_flight", "POB_LAND_INTERLOCK_RETAINED|SHIP:" + ship + "|SCD:" + shipControlDevice + "|REASON:INVALID_STORED_STATE");
        }
    }

    private static void clearPobLandingInterlock(obj_id shipControlDevice, obj_id ship, String reason) throws InterruptedException
    {
        removeObjVar(ship, OBJVAR_POB_LANDING_PENDING);
        removeObjVar(ship, OBJVAR_POB_LANDING_READY_AT);
        if (isIdValid(shipControlDevice))
        {
            sendDirtyObjectMenuNotification(shipControlDevice);
        }
        CustomerServiceLog("atmospheric_flight", "POB_LAND_INTERLOCK_COMPLETE|SHIP:" + ship + "|SCD:" + shipControlDevice + "|REASON:" + reason + "|NOW:" + getGameTime());
    }

    public static void recoverPobLandingInterlock(obj_id shipControlDevice) throws InterruptedException
    {
        obj_id ship = space_transition.getShipFromShipControlDevice(shipControlDevice);
        if (!isIdValid(ship) || !hasObjVar(ship, OBJVAR_POB_LANDING_PENDING))
        {
            return;
        }

        dictionary completion = new dictionary();
        completion.put("ship", ship);
        if (getContainedBy(ship) == shipControlDevice)
        {
            int remaining = getIntObjVar(ship, OBJVAR_POB_LANDING_READY_AT) - getGameTime();
            if (remaining <= 0)
            {
                clearPobLandingInterlock(shipControlDevice, ship, "INITIALIZE_EXPIRED");
            }
            else
            {
                messageTo(shipControlDevice, "completeAtmosphericPobLandingInterlock", completion, (float)remaining, false);
                CustomerServiceLog("atmospheric_flight", "POB_LAND_INTERLOCK_RECOVERED|SHIP:" + ship + "|SCD:" + shipControlDevice + "|REMAINING:" + remaining);
            }
            return;
        }

        Vector players = space_transition.getContainedPlayers(ship);
        if (getTopMostContainer(ship) == ship && !isAtmosphericShip(ship) && (players == null || players.size() == 0))
        {
            messageTo(shipControlDevice, "completeAtmosphericPobLanding", completion, POB_LANDING_PACK_DELAY, false);
            CustomerServiceLog("atmospheric_flight", "POB_LAND_PACK_RECOVERED|SHIP:" + ship + "|SCD:" + shipControlDevice);
        }
    }

    public static boolean enterSpace(obj_id player, String hyperspacePoint) throws InterruptedException
    {
        obj_id ship = getActiveShipForPlayer(player);
        if (!canEnterSpace(player, ship, hyperspacePoint))
        {
            sendSystemMessageTestingOnly(player, "You must pilot your atmospheric ship above 6000 meters and select a valid hyperspace point.");
            return false;
        }

        dictionary verification = new dictionary();
        verification.put("ship", ship);
        verification.put("groundScene", getCurrentSceneName());

        utils.removeScriptVar(ship, LANDING_DEADLINE);
        setObjVar(ship, OBJVAR_SPACE_TRANSITION_PENDING, hyperspacePoint);
        removeObjVar(ship, OBJVAR_ACTIVE);
        messageTo(player, "verifyAtmosphericSpaceTransition", verification, ENTER_SPACE_VERIFY_DELAY, false);
        CustomerServiceLog("atmospheric_flight", "ENTER_SPACE_BEGIN|PLAYER:" + player + "|SHIP:" + ship + "|POINT:" + hyperspacePoint + "|LOCATION:" + getLocation(ship));
        hyperspacePlayerToHyperspacePoint(player, hyperspacePoint, null, true, isGod(player));
        return true;
    }

    public static boolean canEnterSpace(obj_id player, obj_id ship, String hyperspacePoint) throws InterruptedException
    {
        if (!isEnabled() || isSpaceScene() || !isPlanetEnabled(getCurrentSceneName()))
        {
            return false;
        }
        if (!isAtmosphericShip(ship) || getOwner(ship) != player || getPilotId(ship) != player || !isSupportedAtmosphericShip(ship))
        {
            return false;
        }
        if (getLocation(ship).y < ENTER_SPACE_ALTITUDE || hyperspacePoint == null || hyperspacePoint.length() == 0)
        {
            return false;
        }

        String destinationScene = getSceneForHyperspacePoint(hyperspacePoint);
        return destinationScene != null && destinationScene.equals(getMatchingSpaceScene(getCurrentSceneName()));
    }

    public static void verifySpaceTransition(obj_id player, obj_id ship, String groundScene) throws InterruptedException
    {
        if (!isIdValid(ship) || !hasObjVar(ship, OBJVAR_SPACE_TRANSITION_PENDING))
        {
            return;
        }

        removeObjVar(ship, OBJVAR_SPACE_TRANSITION_PENDING);
        if (isSpaceScene())
        {
            removeObjVar(ship, OBJVAR_ACTIVE);
            CustomerServiceLog("atmospheric_flight", "ENTER_SPACE_COMPLETE|PLAYER:" + player + "|SHIP:" + ship + "|SCENE:" + getCurrentSceneName() + "|LOCATION:" + getLocation(ship));
            return;
        }

        if (groundScene != null && groundScene.equals(getCurrentSceneName()) && getOwner(ship) == player && getPilotId(ship) == player)
        {
            setObjVar(ship, OBJVAR_ACTIVE, 1);
            CustomerServiceLog("atmospheric_flight", "ENTER_SPACE_RECOVERED|PLAYER:" + player + "|SHIP:" + ship + "|SCENE:" + getCurrentSceneName() + "|LOCATION:" + getLocation(ship));
            sendSystemMessageTestingOnly(player, "The space transition did not complete. Atmospheric flight controls have been restored.");
        }
    }

    private static float getLaunchAltitude() throws InterruptedException
    {
        String configuredAltitude = getConfigSetting(CONFIG_SECTION, CONFIG_LAUNCH_ALTITUDE);
        if (configuredAltitude == null || configuredAltitude.length() == 0)
        {
            return DEFAULT_LAUNCH_ALTITUDE;
        }

        float altitude = utils.stringToFloat(configuredAltitude);
        return altitude > 0.0f ? altitude : DEFAULT_LAUNCH_ALTITUDE;
    }
}
