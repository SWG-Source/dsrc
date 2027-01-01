package script.outpost.world;

import script.location;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.outpost_world;
import script.library.utils;

/**
 * One installed wayfinding or weather action on an existing world object.
 * The server computes the answer on selection. No data is supplied by a page.
 * In particular, these scripts never move a character or change cell access.
 */
public class directory extends outpost_systems_menu
{
    private static final int MENU = menu_info_types.SERVER_MENU47;
    private static final String INTERIOR = "galaxy.structure/1";
    private static final String REGION = "galaxy.world/1";
    private static final String TERRAIN = "galaxy.terrain/1";
    private static final String WEATHER = "galaxy.atmosphere/1";

    private static Entry installed(obj_id host, obj_id player)
    {
        if (!isIdValid(host) || host.isBeingDestroyed() || !host.isAuthoritative() ||
            !isObjectPersisted(host) || !hasScript(host, "outpost.world.directory") ||
            !atConsole(player, host) || isMob(host))
            return null;
        Entry rule = binding(host, "world", INTERIOR, REGION, TERRAIN, WEATHER);
        if (rule == null)
            return null;
        if (REGION.equals(rule.capability) && (!"public".equals(rule.value("discovery"))
            || !outpost_world.contains(rule.id, host, getStringObjVar(host, "outpost.world.phase"), false)))
            return null;
        if (getLocation(host) == null || INTERIOR.equals(rule.capability) != isIdValid(getLocation(host).cell))
            return null;
        return rule;
    }

    private static String title(Entry rule)
    {
        if (INTERIOR.equals(rule.capability))
            return "Find the nearest exit";
        if (REGION.equals(rule.capability))
            return "Read the local map";
        if (TERRAIN.equals(rule.capability))
            return "Locate the recovery point";
        return "Check local conditions";
    }

    private static String label(String id)
    {
        return id.replace('_', ' ').replace('-', ' ');
    }

    private static String response(Entry rule, obj_id host, obj_id player)
        throws InterruptedException
    {
        if (INTERIOR.equals(rule.capability))
        {
            obj_id cell = getLocation(player).cell;
            if (!isIdValid(cell))
                return null;
            obj_id building = getContainedBy(cell);
            if (!isIdValid(building) || !exists(building) || getCellNames(building) == null)
                return null;
            String start = utils.getCellName(building, cell);
            String[] directions = outpost_world.interiorDirections(rule.id, building, player, start);
            if (directions == null || directions.length == 0)
                return null;
            if (directions.length == 1)
                return "You are already in the exit room.";
            return "Continue through " + label(directions[1]) + " toward "
                + label(directions[directions.length - 1]) + ". Doors remaining: " + (directions.length - 1) + ".";
        }
        String point = getStringObjVar(host, "outpost.world.point");
        String region = getStringObjVar(host, "outpost.world.region");
        String deployment = getStringObjVar(host, "outpost.world.deployment");
        if (WEATHER.equals(rule.capability))
        {
            if (!hasObjVar(host, "outpost.world.epoch") || region == null || deployment == null)
                return null;
            long epoch = outpost_world.epochMillis(getStringObjVar(host, "outpost.world.epoch"));
            String[] tracks = outpost_world.conditions(rule.id, region, deployment, epoch);
            if (tracks == null)
                return null;
            return label(region) + " is in " + label(tracks[0])
                + (tracks[1] == null ? "." : ". Weather: " + label(tracks[1]) + ".")
                + " Light: " + label(tracks[2]) + ". Surface: " + label(tracks[3]) + ".";
        }
        if (point == null)
            return null;
        location target = REGION.equals(rule.capability) ?
            outpost_world.entryPoint(rule.id, getStringObjVar(host, "outpost.world.phase"), point) :
            outpost_world.terrainLanding(rule.id, region, deployment, getStringObjVar(host, "outpost.world.migration"), point);
        if (target == null)
            return null;
        return label(rule.value("region")) + " / " + label(point) + "  (" +
            Math.round(target.x) + ", " + Math.round(target.z) + ").";
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry rule = installed(self, player);
        offerMenu(rule, self, player, menu, MENU, rule == null ? "" : title(rule));
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item == MENU)
        {
            Entry rule = installed(self, player);
            if (chose(rule, self, player, item))
            {
                String text = response(rule, self, player);
                tell(player, text != null ? text : "This information is unavailable for your current location.");
            }
        }
        return SCRIPT_CONTINUE;
    }
}
