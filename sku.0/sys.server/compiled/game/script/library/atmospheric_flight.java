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
    public static final String CONFIG_POB_ENABLED = "atmosphericFlightPobEnabled";
    public static final String OBJVAR_ACTIVE = "atmosphericFlight.active";
    public static final String OBJVAR_SPACE_TRANSITION_PENDING = "atmosphericFlight.spaceTransitionPending";
    public static final String OBJVAR_POB_LANDING_PENDING = "atmosphericFlight.pobLandingPending";
    public static final float DEFAULT_LAUNCH_ALTITUDE = 100.0f;
    public static final float ENTER_SPACE_ALTITUDE = 6000.0f;
    public static final float ENTER_SPACE_VERIFY_DELAY = 8.0f;
    public static final float POB_LANDING_PACK_DELAY = 1.0f;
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

    public static boolean isPobEnabled() throws InterruptedException
    {
        return "true".equalsIgnoreCase(getConfigSetting(CONFIG_SECTION, CONFIG_POB_ENABLED));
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
        if (!isEnabled() || !isGod(player) || isSpaceScene() || !isInWorld(player))
        {
            return false;
        }
        if (!isPlanetEnabled(getCurrentSceneName()) || !isIdValid(ship) || getOwner(ship) != player)
        {
            return false;
        }
        if (getTopMostContainer(ship) == ship || !isSupportedAtmosphericShip(ship))
        {
            return false;
        }

        int locomotion = getLocomotion(player);
        return locomotion != LOCOMOTION_WALKING && locomotion != LOCOMOTION_RUNNING;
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

        if (!space_utils.isShipWithInterior(ship))
        {
            return player == owner;
        }

        return player == owner || space_transition.getContainingShip(player) == ship;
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
        if (!canLaunch(player, ship))
        {
            sendSystemMessageTestingOnly(player, "Atmospheric flight is unavailable for this ship or location.");
            return false;
        }

        location unpackLocation = getLocation(player);
        unpackLocation.cell = null;

        location launchLocation = new location(unpackLocation);
        launchLocation.cell = null;
        launchLocation.y += getLaunchAltitude();

        if (!space_transition.unpackShipForPlayer(player, ship, unpackLocation))
        {
            sendSystemMessageTestingOnly(player, "Unable to launch the ship into atmospheric flight.");
            return false;
        }

        setObjVar(ship, OBJVAR_ACTIVE, 1);
        setLocation(ship, launchLocation);
        CustomerServiceLog("atmospheric_flight", "LAUNCH|PLAYER:" + player + "|SHIP:" + ship + "|LOCATION:" + launchLocation);
        return true;
    }

    public static boolean land(obj_id player) throws InterruptedException
    {
        return land(player, getActiveShipForPlayer(player));
    }

    public static boolean land(obj_id player, obj_id ship) throws InterruptedException
    {
        if (!isAtmosphericShip(ship) || getOwner(ship) != player || getPilotId(ship) != player)
        {
            sendSystemMessageTestingOnly(player, "You are not piloting your ship in atmospheric flight.");
            return false;
        }

        location landingLocation = getLocation(ship);
        landingLocation.cell = null;
        landingLocation.y = getHeightAtLocation(landingLocation.x, landingLocation.z);

        if (space_utils.isShipWithInterior(ship))
        {
            return beginPobLanding(player, ship, landingLocation);
        }

        setLocation(ship, landingLocation);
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
        if (!messageTo(shipControlDevice, "completeAtmosphericPobLanding", completion, POB_LANDING_PACK_DELAY, false))
        {
            removeObjVar(ship, OBJVAR_POB_LANDING_PENDING);
            sendSystemMessageTestingOnly(player, "Unable to schedule POB landing completion.");
            CustomerServiceLog("atmospheric_flight", "POB_LAND_ABORTED|PLAYER:" + player + "|SHIP:" + ship + "|REASON:COMPLETION_NOT_QUEUED");
            return false;
        }

        setLocation(ship, landingLocation);
        removeObjVar(ship, OBJVAR_ACTIVE);

        obj_id pilot = getPilotId(ship);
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

        CustomerServiceLog("atmospheric_flight", "POB_LAND_DISEMBARKED|PLAYER:" + player + "|SHIP:" + ship + "|SCD:" + shipControlDevice + "|LOCATION:" + landingLocation);
        return true;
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
            CustomerServiceLog("atmospheric_flight", "POB_LAND_PACK_ABORTED|OWNER:" + owner + "|SHIP:" + ship + "|SCD:" + shipControlDevice + "|REASON:INVALID_COMPLETION_STATE");
            return;
        }

        Vector players = space_transition.getContainedPlayers(ship);
        if (players != null && players.size() > 0)
        {
            removeObjVar(ship, OBJVAR_POB_LANDING_PENDING);
            CustomerServiceLog("atmospheric_flight", "POB_LAND_PACK_ABORTED|OWNER:" + owner + "|SHIP:" + ship + "|SCD:" + shipControlDevice + "|REASON:PLAYERS_REMAIN|COUNT:" + players.size());
            return;
        }

        removeObjVar(ship, OBJVAR_POB_LANDING_PENDING);
        space_transition.packShip(ship);
        CustomerServiceLog("atmospheric_flight", "POB_LAND_PACKED|OWNER:" + owner + "|SHIP:" + ship + "|SCD:" + shipControlDevice);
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
        if (!isEnabled() || !isGod(player) || isSpaceScene() || !isPlanetEnabled(getCurrentSceneName()))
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
