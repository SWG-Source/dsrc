package script.library;

import script.*;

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
    public static final float DEFAULT_LAUNCH_ALTITUDE = 100.0f;
    public static final float ENTER_SPACE_ALTITUDE = 6000.0f;
    public static final float ENTER_SPACE_VERIFY_DELAY = 8.0f;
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
        setLocation(ship, landingLocation);
        removeObjVar(ship, OBJVAR_ACTIVE);
        CustomerServiceLog("atmospheric_flight", "LAND|PLAYER:" + player + "|SHIP:" + ship + "|LOCATION:" + landingLocation);
        space_transition.packShip(ship);
        return true;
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
