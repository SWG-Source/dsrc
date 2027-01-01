package script.library;

import script.dictionary;
import script.location;
import script.menu_info;
import script.menu_info_data;
import script.menu_info_types;
import script.obj_id;
import script.string_id;
import script.library.outpost_release.Entry;

/** Server-side radial offers. The client can only select a menu and answer a specific SUI page. */
public final class outpost_items_menu extends outpost_items_support
{
    private outpost_items_menu() {}

    private static final int USE = menu_info_types.SERVER_MENU46;
    private static final String MENU = ROOT + "menu";
    private static final String CONFIRM = ROOT + "confirm";
    private static final String[] ACTIONS = {
        "galaxy.assembly/1", "galaxy.placement/1", "galaxy.interaction/1", "galaxy.exhibit/1",
        "galaxy.hireling/1", "galaxy.companion/1", "galaxy.equipment/1", "galaxy.transit/1",
        "galaxy.activity/1", "galaxy.custody/1", "galaxy.consent/1"
    };

    public static void refusal(obj_id player, RuntimeException failure)
    {
        if (here(player) && isPlayer(player))
            sendSystemMessage(player, failure instanceof Refusal ? failure.getMessage() :
                "This service is unavailable. Ask the operator to check its installation.", null);
    }

    private static Entry resolve(obj_id object)
    {
        String key = binding(object, PRIMARY);
        for (String capability : ACTIONS)
        {
            if (!outpost_release.has(key, capability))
                continue;
            Entry rule = outpost_release.require(key, capability);
            installed(object, rule);
            if ("galaxy.interaction/1".equals(capability) || "galaxy.custody/1".equals(capability))
            {
                String other = binding(object, REVERSE);
                if (other != null)
                {
                    Entry alternate = outpost_release.require(other, "galaxy.interaction/1");
                    installed(object, alternate);
                    matchingTemplate(object, alternate.value("provider"));
                    if ("galaxy.custody/1".equals(capability))
                        exact(alternate, "transition", "off");
                    if (outpost_items_house.canSwitch(alternate, object))
                        return alternate;
                }
            }
            return rule;
        }
        throw new Refusal("The object has no current Outpost action.");
    }

    private static int nextHeading(Entry rule, obj_id object)
    {
        float current = getYaw(object);
        requireState(Float.isFinite(current) && current != -1, "The current heading is unavailable.");
        int yaw = Math.floorMod(Math.round(current), 360);
        String[] choices = rule.list("rotations");
        for (int i = 0; i < choices.length; ++i)
            if (Integer.parseInt(choices[i]) == yaw)
                return Integer.parseInt(choices[(i + 1) % choices.length]);
        throw new Refusal("The current heading is outside the approved rotations.");
    }

    private static String prompt(Entry rule, obj_id player, obj_id provider) throws InterruptedException
    {
        switch (rule.capability)
        {
            case "galaxy.assembly/1":
                directInventory(player, provider);
                matchingTemplate(provider, rule.list("slots")[0]);
                return "Record one collection credit for all four eligible pieces? The pieces stay intact. This action does not issue a deed.";
            case "galaxy.placement/1":
                room(player, provider, true);
                matchingTemplate(provider, rule.value("item"));
                return "Turn this fixture to " + nextHeading(rule, provider) + " degrees without moving it?";
            case "galaxy.interaction/1":
                room(player, provider, true);
                matchingTemplate(provider, rule.value("provider"));
                requireState(outpost_items_house.canSwitch(rule, provider), "The switch state has changed.");
                return "Turn this fixture " + rule.value("transition") + "?";
            case "galaxy.exhibit/1":
                room(player, provider, true);
                matchingTemplate(provider, rule.value("display"));
                return "Switch the hologram to its next installed projection quality?";
            case "galaxy.hireling/1":
                room(player, provider, false);
                return "Request the venue’s greeting?";
            case "galaxy.companion/1":
                matchingTemplate(provider, rule.value("device"));
                requireState(same(getContainedBy(provider), utils.getDatapad(player)), "Use your own familiar’s control device.");
                return "Ask your active familiar to follow you?";
            case "galaxy.equipment/1":
                directInventory(player, provider);
                matchingTemplate(provider, rule.value("family"));
                return "Equip the selected item in your empty " + rule.value("slots") + " slot?";
            case "galaxy.transit/1":
                room(player, provider, true);
                return "Move to the installed arrival marker in this room? This trip is free.";
            case "galaxy.activity/1":
            case "galaxy.custody/1":
            case "galaxy.consent/1":
                return outpost_items_sessions.prompt(rule, player, provider);
            default: throw new Refusal("Unsupported service.");
        }
    }

    // The local menu index is temporary. Bind its offer to the business key
    // as well as the executable entry and the current state of its target.
    private static String action(Entry rule)
    {
        switch (rule.capability)
        {
            case "galaxy.interaction/1": return rule.value("action");
            case "galaxy.transit/1": return rule.value("route");
            case "galaxy.assembly/1": return rule.value("recipe") + "/" + rule.value("revision");
            case "galaxy.custody/1":
            case "galaxy.consent/1": return rule.value("policy") + "/" + rule.value("revision");
            default: return rule.id;
        }
    }

    private static long revision(Entry rule, obj_id object) throws InterruptedException
    {
        switch (rule.capability)
        {
            case "galaxy.interaction/1": return outpost_items_house.switchRevision(object);
            case "galaxy.placement/1": return Float.floatToIntBits(getYaw(object));
            case "galaxy.exhibit/1": return getHologramType(object);
            case "galaxy.activity/1":
            case "galaxy.custody/1":
            case "galaxy.consent/1":
                return outpost_items_sessions.revision(object);
            default: return 0L;
        }
    }

    public static void menu(obj_id object, obj_id player, menu_info options) throws InterruptedException
    {
        actor(player);
        if (options == null || options.getMenuItemByType(USE) != null)
            return;
        Entry rule = resolve(object);
        String question = prompt(rule, player, object);
        string_id label = "galaxy.interaction/1".equals(rule.capability)
            ? line(rule.value("label")) : new string_id("ui_radial", "item_use");
        dictionary offer = new dictionary();
        offer.put("object", object);
        offer.put("player", player);
        offer.put("id", rule.id);
        offer.put("action", action(rule));
        offer.put("pin", rule.fingerprint);
        offer.put("release", outpost_release.release());
        offer.put("revision", revision(rule, object));
        offer.put("question", question);
        offer.put("parent", getContainedBy(object));
        location at = getLocation(player);
        requireState(finite(at), "Your location is unavailable.");
        offer.put("area", at.area);
        if (isIdValid(at.cell))
            offer.put("cell", at.cell);
        int index = options.addRootMenu(USE, label);
        if (index > 0)
        {
            menu_info_data data = options.getMenuItemById(index);
            if (data != null && utils.setScriptVar(player, MENU, offer))
                data.setServerNotify(true);
        }
    }

    private static Entry check(obj_id object, obj_id player, dictionary offer) throws InterruptedException
    {
        actor(player);
        Entry rule = resolve(object);
        location at = getLocation(player);
        requireState(offer != null && finite(at) && same(offer.getObjId("object"), object) &&
            same(offer.getObjId("player"), player) && same(offer.getObjId("parent"), getContainedBy(object)) &&
            rule.id.equals(offer.getString("id")) && rule.fingerprint.equals(offer.getString("pin")) &&
            action(rule).equals(offer.getString("action")) &&
            outpost_release.release().equals(offer.getString("release")) &&
            at.area.equals(offer.getString("area")) &&
            (offer.containsKey("cell") ? same(at.cell, offer.getObjId("cell")) : !isIdValid(at.cell)) &&
            prompt(rule, player, object).equals(offer.getString("question")) &&
            revision(rule, object) == offer.getLong("revision"),
            "The offer has changed. Reopen the object menu.");
        return rule;
    }

    public static void select(obj_id object, obj_id player, int item) throws InterruptedException
    {
        if (item != USE || !here(player) || !utils.hasScriptVar(player, MENU))
            return;
        dictionary offer = utils.getDictionaryScriptVar(player, MENU);
        if (offer == null || !same(object, offer.getObjId("object")))
            return;
        utils.removeScriptVar(player, MENU);
        check(object, player, offer);
        int page = sui.msgbox(object, player, offer.getString("question"), sui.YES_NO, "Outpost", "outpostConfirm");
        requireState(page >= 0, "The confirmation could not be opened.");
        offer.put("page", page);
        requireState(utils.setScriptVar(player, CONFIRM, offer), "The offer could not be recorded.");
    }

    public static void confirm(obj_id object, dictionary params) throws InterruptedException
    {
        if (params == null || !params.containsKey("pageId"))
            return;
        obj_id player = sui.getPlayerId(params);
        if (!here(player) || !utils.hasScriptVar(player, CONFIRM))
            return;
        dictionary offer = utils.getDictionaryScriptVar(player, CONFIRM);
        if (offer == null || !same(object, offer.getObjId("object")) ||
            !same(player, offer.getObjId("player")) || params.getInt("pageId") != offer.getInt("page"))
            return;
        utils.removeScriptVar(player, CONFIRM);
        if (sui.getIntButtonPressed(params) != sui.BP_OK)
            return;
        Entry rule = check(object, player, offer);
        long previous = offer.getLong("revision");
        switch (rule.capability)
        {
            case "galaxy.assembly/1":
                boolean fresh = outpost_items.assembly(rule.id, player, object);
                sendSystemMessage(player, fresh ? "Collection credit recorded." : "This collection was already credited.", null);
                return;
            case "galaxy.placement/1":
                outpost_items_house.placement(rule.id, player, object, nextHeading(rule, object));
                return;
            case "galaxy.interaction/1":
                outpost_items_house.interaction(rule.id, player, object, previous);
                return;
            case "galaxy.exhibit/1":
                outpost_items_house.exhibit(rule.id, player, object);
                return;
            case "galaxy.hireling/1":
                outpost_items_house.hireling(rule.id, player, object);
                return;
            case "galaxy.companion/1":
                outpost_items.companion(rule.id, player, object);
                return;
            case "galaxy.equipment/1":
                outpost_items.equipment(rule.id, player, object);
                return;
            case "galaxy.transit/1":
                outpost_items_house.transit(rule.id, player, object);
                return;
            case "galaxy.activity/1":
                outpost_items_sessions.activity(rule.id, player, object, previous);
                return;
            case "galaxy.custody/1":
                outpost_items_sessions.custody(rule.id, player, object, previous);
                return;
            case "galaxy.consent/1":
                outpost_items_sessions.consent(rule.id, player, object, previous);
                return;
            default: throw new Refusal("Unsupported service.");
        }
    }
}
