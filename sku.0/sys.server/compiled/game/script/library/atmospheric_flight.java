package script.library;

import script.*;

public class atmospheric_flight extends script.base_script
{
    public static final String CONFIG_SECTION = "GameServer";
    public static final String CONFIG_ENABLED = "atmosphericFlightEnabled";
    public static final String CONFIG_PLANETS = "atmosphericFlightPlanets";
    public static final String CONFIG_LAUNCH_ALTITUDE = "atmosphericFlightLaunchAltitude";
    public static final String CONFIG_COLLISION_DAMAGE_ENABLED = "atmosphericFlightCollisionDamageEnabled";
    public static final String OBJVAR_ACTIVE = "atmosphericFlight.active";
    public static final float DEFAULT_LAUNCH_ALTITUDE = 100.0f;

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
        if (getTopMostContainer(ship) == ship || space_utils.isShipWithInterior(ship))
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
