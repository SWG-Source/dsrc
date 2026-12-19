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
    private static final String LAUNCH_POINT = "atmosphericFlight.launchPoint";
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
    // Live describes approximately normal character run speed (GU21.5/GU22).
    // Use one policy for every implemented ship-to-ground damage path.
    public static final float MINIMUM_SHIP_TO_GROUND_SPEED = 7.0f;
    public static final String GROUND_ATTACK_SPEED_WARNING = "atmosphericFlight.groundAttackSpeedWarning";
    public static final float DEFAULT_LAUNCH_ALTITUDE = 100.0f;
    public static final float ENTER_SPACE_ALTITUDE = 6000.0f;
    public static final float ENTER_SPACE_VERIFY_DELAY = 8.0f;
    public static final float DESTRUCTION_VERIFY_DELAY = 8.0f;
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

        obj_id pilot = getPilotId(ship);
        if (!isIdValid(pilot) || !exists(pilot))
        {
            return "That atmospheric ship does not have a valid pilot.";
        }
        if (battlefieldBlocksShipFire(player) || battlefieldParticipant(pilot) ||
            isBattlefieldLocation(getWorldLocation(ship)))
            return "Air-to-ground combat is disabled in battlefields.";
        if (group.inSameGroup(player, pilot))
        {
            return "You cannot attack a ship piloted by a member of your group.";
        }
        if (pvpGetType(player) != PVPTYPE_DECLARED)
        {
            return "You must be Special Forces to attack an atmospheric ship.";
        }
        if (pvpGetType(pilot) != PVPTYPE_DECLARED)
        {
            return "The ship's pilot is not Special Forces.";
        }

        int playerFaction = pvpGetAlignedFaction(player);
        int pilotFaction = pvpGetAlignedFaction(pilot);
        boolean opposingFactions =
            (playerFaction == FACTION_REBEL_HASH && pilotFaction == FACTION_IMPERIAL_HASH) ||
            (playerFaction == FACTION_IMPERIAL_HASH && pilotFaction == FACTION_REBEL_HASH);
        if (!opposingFactions)
        {
            return "Only opposing Rebel and Imperial Special Forces players may attack each other.";
        }
        if (!hasObjVar(ship, "spaceFaction.overt") || !hasObjVar(ship, "spaceFaction.FactionOverride") || pvpGetType(ship) != PVPTYPE_DECLARED)
        {
            return "The atmospheric ship is not registered as Special Forces.";
        }
        if (getIntObjVar(ship, "spaceFaction.FactionOverride") != pilotFaction)
        {
            return "The atmospheric ship's registered faction does not match its pilot.";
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
        obj_id shooter = resolveGroundShooter(ship, weaponIndex, fromPlayerAutoTurret);
        if (!isIdValid(shooter) || battlefieldParticipant(shooter))
            return null;
        obj_id pilot = getPilotId(ship);
        if (shooter != pilot && battlefieldParticipant(pilot))
            return null;
        return isBattlefieldLocation(getWorldLocation(ship)) ? null : shooter;
    }

    private static obj_id resolveGroundShooter(obj_id ship, int weaponIndex, boolean fromPlayerAutoTurret) throws InterruptedException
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

    // Keep malformed overrides from disabling combat or producing non-finite damage.
    public static float numericSetting(String key, float fallback, float minimum, float maximum)
    {
        String raw = getConfigSetting("GameServer", key);
        if (raw == null || raw.trim().isEmpty())
            return fallback;
        try
        {
            float value = Float.parseFloat(raw);
            if (value >= minimum && value <= maximum)
                return value;
        }
        catch (NumberFormatException ignored) {}
        return fallback;
    }

    private static float minimumAttackSpeed()
    {
        return numericSetting("atmosphericFlightMinimumAttackSpeed", MINIMUM_SHIP_TO_GROUND_SPEED, 0, Float.MAX_VALUE);
    }

    public static boolean isShipToGroundSpeedAllowed(float speed)
    {
        return !Float.isNaN(speed) && !Float.isInfinite(speed) && speed > minimumAttackSpeed();
    }

    public static void warnShipToGroundSpeed(obj_id shooter) throws InterruptedException
    {
        int now = getGameTime();
        if (!utils.hasScriptVar(shooter, GROUND_ATTACK_SPEED_WARNING) || utils.getIntScriptVar(shooter, GROUND_ATTACK_SPEED_WARNING) <= now)
        {
            sendSystemMessageTestingOnly(shooter, "Fly faster than " + minimumAttackSpeed() + " m/s to damage ground targets.");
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

    public static boolean battlefieldParticipant(obj_id player) throws InterruptedException
    {
        return isIdValid(player) && exists(player) && utils.hasScriptVar(player, "battlefield.active");
    }

    // Match PlayerShipController's overflight check. GCW regions have normal PvP
    // type, whereas older battlefields use the PvP/PvE region types.
    public static boolean isBattlefieldLocation(location point) throws InterruptedException
    {
        if (point == null)
            return true;
        region[] areas = getRegionsAtPoint(point);
        if (areas == null)
            return false;
        for (region area : areas)
        {
            if (area == null)
                continue;
            String name = area.getName();
            if (area.getPvPType() == regions.PVP_REGION_TYPE_BATTLEFIELD_PVP ||
                area.getPvPType() == regions.PVP_REGION_TYPE_BATTLEFIELD_PVE ||
                (name != null && name.startsWith(gcw.PVP_BATTLEFIELD_REGION + "_")))
                return true;
        }
        return false;
    }

    public static boolean battlefieldBlocksShipFire(obj_id target) throws InterruptedException
    {
        return (isPlayer(target) && battlefieldParticipant(target)) || isBattlefieldLocation(getWorldLocation(target));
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
        if (isAirborneOccupant(target) || isDead(target) || isIncapacitated(target) || shooter == target || group.inSameGroup(shooter, target))
        {
            return false;
        }
        if (getDistance(ship, target) > GROUND_TO_AIR_RANGE || battlefieldBlocksShipFire(target))
        {
            return false;
        }
        if (!passesRestussCombatCheck(ship, shooter, target))
            return false;
        return pvpCanAttack(shooter, target) && checkShipToGroundSpeed(ship, shooter);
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
        damage *= armorEffectiveness;
        damage *= 0.5f;
        damage *= 1.0f + ((float)getEnhancedSkillStatisticModifierUncapped(ship, "ship_weapon_damage") / 100.0f);
        return Math.max(1, Math.round(damage));
    }

    public static int getShipGunDamageAgainstGroundObject(obj_id ship, int slot) throws InterruptedException
    {
        return Math.round(rollGroundObjectDamage(ship, slot));
    }

    // Retain fractional damage until patrol speed and PvE modifiers have been applied.
    public static float rollGroundObjectDamage(obj_id ship, int slot) throws InterruptedException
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
        return Float.isFinite(damage) ? Math.max(1.0f, damage) : 0.0f;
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
        if (battlefieldBlocksShipFire(player))
            return false;
        if (isPobLandingInterlockActive(ship))
        {
            CustomerServiceLog("atmospheric_flight", "POB_LAUNCH_BLOCKED|PLAYER:" + player + "|SHIP:" + ship + "|READY_AT:" + getIntObjVar(ship, OBJVAR_POB_LANDING_READY_AT) + "|NOW:" + getGameTime());
            return false;
        }
        if (getTopMostContainer(ship) == ship || !isSupportedAtmosphericShip(ship))
        {
            return false;
        }

        int locomotion = getLocomotion(player);
        return locomotion != LOCOMOTION_WALKING && locomotion != LOCOMOTION_RUNNING;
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

    // Check current containment at resolution time. A target can board during a queued ground action.
    public static boolean isAirborneOccupant(obj_id target) throws InterruptedException
    {
        return isIdValid(target) && exists(target) && isPlayer(target) && !isSpaceScene() &&
            isIdValid(getActiveShipForPlayer(target));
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
            return player == owner;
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

        location unpackLocation = getLocation(player);
        unpackLocation.cell = null;
        if (isBattlefieldLocation(unpackLocation))
        {
            sendSystemMessageTestingOnly(player, "You cannot launch inside a battlefield.");
            return false;
        }

        Vector passengers = getValidPobPassengers(player, ship, requestedPassengers);

        location launchLocation = new location(unpackLocation);
        launchLocation.cell = null;
        launchLocation.y += getLaunchAltitude();

        // Mark the ship active before unpacking it.  Unpack creates the ground
        // network observation volume, and nearby non-god clients must pass the
        // ship visibility check on that first volume entry.
        setObjVar(ship, OBJVAR_ACTIVE, 1);
        if (!space_transition.unpackShipForPlayer(player, ship, unpackLocation))
        {
            removeObjVar(ship, OBJVAR_ACTIVE);
            sendSystemMessageTestingOnly(player, "Unable to launch the ship into atmospheric flight.");
            return false;
        }

        restorePvpStatus(ship);
        setObjVar(ship, LAUNCH_POINT, unpackLocation);
        setLocation(ship, launchLocation);
        boardPobPassengers(player, ship, passengers, unpackLocation, launchLocation);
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
            if (battlefieldBlocksShipFire(passenger))
            {
                logPobPassengerRejected(player, passenger, ship, "BATTLEFIELD");
                sendSystemMessageTestingOnly(passenger, "You cannot board an atmospheric ship from a battlefield.");
                continue;
            }
            if (!features.isSpaceEdition(passenger))
            {
                logPobPassengerRejected(player, passenger, ship, "NO_SPACE_EXPANSION");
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

    public static boolean land(obj_id player) throws InterruptedException
    {
        return land(player, getActiveShipForPlayer(player));
    }

    public static boolean land(obj_id player, obj_id ship) throws InterruptedException
    {
        return land(player, ship, false);
    }

    public static boolean landOnLogout(obj_id player, obj_id ship) throws InterruptedException
    {
        return land(player, ship, true);
    }

    public static boolean isRestussAirspace(location point) throws InterruptedException
    {
        if (point == null || !"rori".equals(point.area))
            return false;
        region[] areas = getRegionsAtPoint(point);
        if (areas != null)
            for (region area : areas)
                if (area != null && restuss_event.PVP_REGION_NAME.equals(area.getName()))
                    return true;
        return false;
    }

    public static boolean passesRestussCombatCheck(obj_id ship, obj_id shooter, obj_id target) throws InterruptedException
    {
        if (!"rori".equals(getCurrentSceneName()) ||
            (!isRestussAirspace(getWorldLocation(ship)) && !isRestussAirspace(getWorldLocation(target))))
            return true;
        return canFightInRestuss(ship, shooter);
    }

    // Ground declaration alone cannot substitute for a registered ship.
    private static boolean canFightInRestuss(obj_id ship, obj_id shooter) throws InterruptedException
    {
        if (!isPvpEnabled() || !hasObjVar(ship, "spaceFaction.overt") ||
            !hasObjVar(ship, "spaceFaction.FactionOverride") || pvpGetType(ship) != PVPTYPE_DECLARED)
            return false;
        int faction = shipGetSpaceFaction(ship);
        obj_id pilot = getPilotId(ship);
        return (faction == FACTION_REBEL_HASH || faction == FACTION_IMPERIAL_HASH) &&
            getIntObjVar(ship, "spaceFaction.FactionOverride") == faction &&
            canEnterRestuss(pilot, faction) && (shooter == pilot || canEnterRestuss(shooter, faction));
    }

    private static boolean canEnterRestuss(obj_id player, int faction) throws InterruptedException
    {
        return isIdValid(player) && exists(player) && getLevel(player) >= 75 &&
            pvpGetType(player) == PVPTYPE_DECLARED && pvpGetAlignedFaction(player) == faction;
    }

    public static String restussLandingFailure(obj_id ship, location point) throws InterruptedException
    {
        if (!isRestussAirspace(point))
            return null;
        if (!isPvpEnabled())
            return "Atmospheric PvP is disabled. Land outside Restuss.";
        int faction = shipGetSpaceFaction(ship);
        if ((faction != FACTION_REBEL_HASH && faction != FACTION_IMPERIAL_HASH) ||
            !hasObjVar(ship, "spaceFaction.overt") || pvpGetType(ship) != PVPTYPE_DECLARED)
            return "Register your ship as Special Forces outside Restuss before landing here.";
        String crewFailure = "Restuss requires the pilot and all passengers to be level 75 or higher and ground Special Forces of the ship's faction.";
        if (!canEnterRestuss(getPilotId(ship), faction))
            return crewFailure;
        Vector crew = space_transition.getContainedPlayers(ship);
        if (crew != null)
            for (Object member : crew)
                if (!canEnterRestuss((obj_id)member, faction))
                    return crewFailure;
        if (!(point.y - getHeightAtLocation(point.x, point.z) <= 150.0f))
            return "Descend to 150 m or less above terrain to land in Restuss.";
        return null;
    }

    // Touchdown need not cross a region boundary. Restore the ground region flag
    // after validation even when OnEnterRegion fired only during the flyover.
    private static void markRestussLanding(obj_id ship, location point) throws InterruptedException
    {
        if (!isRestussAirspace(point))
            return;
        utils.setScriptVar(getPilotId(ship), factions.IN_ADHOC_PVP_AREA, true);
        Vector crew = space_transition.getContainedPlayers(ship);
        if (crew != null)
            for (Object member : crew)
                utils.setScriptVar((obj_id)member, factions.IN_ADHOC_PVP_AREA, true);
    }

    private static boolean safeRecoveryLocation(location point) throws InterruptedException
    {
        return !isBattlefieldLocation(point) && !isRestussAirspace(point);
    }

    private static location recoveryPoint(obj_id ship, location point) throws InterruptedException
    {
        if (safeRecoveryLocation(point))
            return point;
        location launch = hasObjVar(ship, LAUNCH_POINT) ? getLocationObjVar(ship, LAUNCH_POINT) : null;
        if (launch != null && point.area.equals(launch.area) && safeRecoveryLocation(launch))
            return launch;

        // Already airborne when the restriction was installed. Find ground beyond the perimeter.
        for (int distance = 100; distance <= 2000; distance += 100)
        {
            for (int sign = -1; sign <= 1; sign += 2)
            {
                location outside = new location(point);
                outside.x += sign * distance;
                if (Math.abs(outside.x) < 8000 && safeRecoveryLocation(outside))
                {
                    outside.y = getHeightAtLocation(outside.x, outside.z);
                    return outside;
                }
            }
        }
        return null;
    }

    private static boolean land(obj_id player, obj_id ship, boolean logout) throws InterruptedException
    {
        if (!isAtmosphericShip(ship) || getOwner(ship) != player || getPilotId(ship) != player)
        {
            sendSystemMessageTestingOnly(player, "You are not piloting your ship in atmospheric flight.");
            return false;
        }

        location landingLocation = getLocation(ship);
        landingLocation.cell = null;
        if (logout)
        {
            landingLocation = recoveryPoint(ship, landingLocation);
            if (landingLocation == null)
                return false;
        }
        else if (isBattlefieldLocation(landingLocation))
        {
            sendSystemMessageTestingOnly(player, "You cannot land inside a battlefield. Fly beyond its boundary first.");
            return false;
        }
        else
        {
            String failure = restussLandingFailure(ship, landingLocation);
            if (failure != null)
            {
                sendSystemMessageTestingOnly(player, failure);
                return false;
            }
        }
        landingLocation.y = getHeightAtLocation(landingLocation.x, landingLocation.z);

        if (space_utils.isShipWithInterior(ship))
        {
            return beginPobLanding(player, ship, landingLocation);
        }

        setLocation(ship, landingLocation);
        markRestussLanding(ship, landingLocation);
        removeObjVar(ship, OBJVAR_ACTIVE);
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
        markRestussLanding(ship, landingLocation);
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

        String destinationScene = getDestructionSpaceScene(crashLocation.area);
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
        location safeGround = recoveryPoint(ship, crashLocation);
        if (safeGround != null)
            crashLocation = safeGround;
        obj_id owner = getOwner(ship);

        Vector players = space_utils.getPlayersInShip(ship);
        if (players != null)
        {
            for (Object playerEntry : players)
            {
                obj_id containedPlayer = (obj_id)playerEntry;
                groundquests.sendSignal(containedPlayer, "smugglerEnemyIncap");
                sendSystemMessage(containedPlayer, new string_id("space/space_interaction", "your_ship_esploded"));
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
        CustomerServiceLog("atmospheric_flight", "DESTROYED_FIGHTER_EMERGENCY_RECOVERY|OWNER:" + owner + "|SHIP:" + ship + "|LOCATION:" + crashLocation + "|REASON:" + reason);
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

    private static String getDestructionSpaceScene(String groundScene) throws InterruptedException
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
        return destinationScene != null && destinationScene.startsWith("space_");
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
