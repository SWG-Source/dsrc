package script.outpost.systems;

import script.menu_info;
import script.menu_info_data;
import script.menu_info_types;
import script.obj_id;
import script.library.factions;
import script.library.outpost_extension;
import script.library.outpost_release;
import script.library.outpost_release.Entry;
import script.library.outpost_social_service;
import script.library.outpost_systems_combat;
import script.library.outpost_systems_story;

/** Bind only to a dedicated object with no competing ITEM_USE action. */
public class quest_terminal extends script.base_script
{
    private static final String ENTRY = "outpost.systems.questId";
    private static final String SUPPLY = "outpost.social.supply.entry";

    /** Only an enrolled mission kiosk can turn a current supply decision into a mission offer. */
    private static boolean maySupply(obj_id host, obj_id player) throws InterruptedException
    {
        String id = getStringObjVar(host, SUPPLY);
        if (id == null || id.isEmpty()) return false;
        try
        {
            Entry rule = outpost_extension.require(id, "M366");
            outpost_extension.authorize(rule, host);
            Entry front = outpost_extension.binding(rule);
            String service = getStringObjVar(host, "outpost.systems.service");
            if (!front.id.equals(getStringObjVar(host, "outpost.systems.factionId"))
                || !front.fingerprint.equals(getStringObjVar(host, "outpost.systems.factionPin"))
                || service == null || !factions.isActiveRebel(player)
                || !outpost_systems_combat.faction(front.id, host, player, service)) return false;
            long revision = outpost_social_service.updateSupply(id, host);
            return outpost_social_service.supplied(id, host, player, revision, service);
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable)
        {
            return false;
        }
    }

    // Any part of a faction binding opts into mandatory access checks.
    private static boolean mayOffer(obj_id host, obj_id player) throws InterruptedException
    {
        if (hasObjVar(host, SUPPLY)) return maySupply(host, player);
        if (!hasObjVar(host, "outpost.systems.factionId") && !hasObjVar(host, "outpost.systems.factionPin")
            && !hasObjVar(host, "outpost.systems.service"))
            return true;
        String id = getStringObjVar(host, "outpost.systems.factionId");
        return outpost_release.has(id, "galaxy.faction/1")
            && outpost_release.require(id, "galaxy.faction/1").fingerprint
                .equals(getStringObjVar(host, "outpost.systems.factionPin"))
            && outpost_systems_combat.faction(id, host, player, getStringObjVar(host, "outpost.systems.service"));
    }

    private static boolean installed(obj_id host, String id)
    {
        return outpost_release.has(id, "galaxy.quest/1")
            && outpost_release.require(id, "galaxy.quest/1").fingerprint
                .equals(getStringObjVar(host, "outpost.systems.questPin"));
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (!installed(self, getStringObjVar(self, ENTRY)))
            return SCRIPT_CONTINUE;
        menu_info_data use = menu.getMenuItemByType(menu_info_types.ITEM_USE);
        if (use == null)
            menu.addRootMenu(menu_info_types.ITEM_USE, null);
        else
            use.setServerNotify(true);
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        String id = getStringObjVar(self, ENTRY);
        if (item == menu_info_types.ITEM_USE && installed(self, id) && isIdValid(player) && isPlayer(player))
        {
            if (!mayOffer(self, player))
                sendSystemMessage(player, hasObjVar(self, SUPPLY)
                    ? "This mission requires an eligible Rebel and a connected Alliance supply route."
                    : "This mission requires active service with the controlling faction and an eligible rank.", null);
            else if (!outpost_systems_story.quest(id, self, player))
                sendSystemMessage(player, "No new mission is available to this character. Check your journal and distance from the terminal.", null);
        }
        return SCRIPT_CONTINUE;
    }
}
