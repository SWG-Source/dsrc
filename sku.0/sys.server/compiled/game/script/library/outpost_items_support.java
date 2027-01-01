package script.library;

import script.location;
import script.obj_id;
import script.string_id;
import script.library.outpost_release.Entry;

/** Common checks for server dispatch. Never use a client field as a binding. */
abstract class outpost_items_support extends script.base_script
{
    static final String ROOT = "outpost.items.";
    static final String PRIMARY = ROOT + "entry";
    static final String REVERSE = ROOT + "reverse";
    static final String GRANT = ROOT + "grant";
    static final String BENEFIT = ROOT + "benefit";

    static final class Refusal extends IllegalArgumentException
    {
        private static final long serialVersionUID = 1L;
        Refusal(String message) { super(message); }
    }

    static void requireState(boolean ok, String message)
    {
        if (!ok)
            throw new Refusal(message);
    }

    static boolean here(obj_id object)
    {
        return isIdValid(object) && object.isAuthoritative() && !object.isBeingDestroyed() && exists(object);
    }

    static boolean same(obj_id a, obj_id b)
    {
        return isIdValid(a) && isIdValid(b) && a.equals(b);
    }

    static void actor(obj_id player)
    {
        requireState(here(player) && isPlayer(player) && isInWorld(player) && isPlayerConnected(player) &&
            !isDead(player) && !isIncapacitated(player), "An active character is required.");
    }

    static void peaceful(obj_id player) throws InterruptedException
    {
        actor(player);
        requireState(!combat.isInCombat(player) && getState(player, STATE_RIDING_MOUNT) == 0,
            "Leave combat and dismount before using this action.");
    }

    static String binding(obj_id provider, String key)
    {
        return here(provider) && hasObjVar(provider, key) ? getStringObjVar(provider, key) : null;
    }

    // The server's object template or maintainer selects an approved immutable
    // entry and pins it here. An old installation cannot adopt a new revision
    // merely because the stable name stayed the same.
    static boolean pinned(obj_id provider, Entry rule, String key)
    {
        return rule.id.equals(binding(provider, key)) &&
            rule.fingerprint.equals(binding(provider, key + "Pin"));
    }

    static void installed(obj_id provider, Entry rule)
    {
        requireState(pinned(provider, rule, PRIMARY) ||
            ("galaxy.interaction/1".equals(rule.capability) && pinned(provider, rule, REVERSE)),
            "The installation has changed. Ask the operator to review this binding.");
    }

    static void exact(Entry rule, String field, String expected)
    {
        requireState(expected.equals(rule.value(field)), "This server does not support the selected rule.");
    }

    static void selected(Entry rule, String field, String expected)
    {
        for (String option : rule.list(field))
            if (option.equals(expected))
                return;
        throw new Refusal("This selection is unavailable for the current object.");
    }

    static void matchingTemplate(obj_id object, String template)
    {
        requireState(here(object) && template.equals(getTemplateName(object)),
            "The expected object is unavailable.");
    }

    static obj_id directInventory(obj_id player, obj_id item) throws InterruptedException
    {
        actor(player);
        obj_id bag = utils.getInventoryContainer(player);
        requireState(here(bag) && same(player, getContainedBy(bag)) && here(item) &&
            same(bag, getContainedBy(item)) && !isInSecureTrade(item),
            "Use an item directly in your inventory and finish any pending trade.");
        return bag;
    }

    static boolean finite(location point)
    {
        return point != null && point.area != null && Float.isFinite(point.x) &&
            Float.isFinite(point.y) && Float.isFinite(point.z);
    }

    // The engine's terminal interaction range is an upper bound. Location,
    // visibility and property permissions must still apply independently.
    static void withinReach(obj_id player, obj_id object)
    {
        actor(player);
        requireState(here(object) && isInWorld(object), "The target has left the area.");
        location at = getLocation(player), where = getLocation(object);
        requireState(finite(at) && finite(where) && at.area.equals(where.area) &&
            (same(at.cell, where.cell) || (!isIdValid(at.cell) && !isIdValid(where.cell))),
            "Stand in the same room as the target.");
        float distance = getDistance(player, object);
        requireState(distance >= 0 && distance <= travel.MAXIMUM_TERMINAL_DISTANCE && canSee(player, object),
            "Move closer and keep the target in sight.");
    }

    static obj_id room(obj_id player, obj_id provider, boolean ownerOnly) throws InterruptedException
    {
        withinReach(player, provider);
        obj_id cell = getLocation(provider).cell;
        requireState(here(cell) && same(cell, getContainedBy(provider)), "The station must be installed in a room.");
        obj_id building = getContainedBy(cell);
        requireState(here(building) && player_structure.isPlayerStructure(building) &&
            !player_structure.isBanned(building, player), "This venue is unavailable.");
        boolean owner = same(getOwner(building), player);
        requireState(owner || (!ownerOnly && (permissionsIsPublic(building) || player_structure.canEnter(building, player))),
            "The property owner must authorize this action.");
        return building;
    }

    static string_id line(String key)
    {
        int colon = key.indexOf(':');
        requireState(colon > 0 && colon < key.length() - 1 && colon == key.lastIndexOf(':'),
            "An approved localized line is required.");
        return new string_id(key.substring(0, colon), key.substring(colon + 1));
    }

    static boolean empty(String value)
    {
        return value == null || value.isEmpty();
    }
}
