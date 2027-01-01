package script.outpost.systems;

import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.sui;

/** A fitting station, recognition stand, landmark or explicit NPC training target. */
public class field_station extends outpost_systems_menu
{
    static final String ACTOR = "outpost.systems.participant";
    static final String SCRIPT = "outpost.systems.field_station";
    static final String FIT = "galaxy.avatar/1";
    static final String CREDIT = "galaxy.progression/1";
    static final String LANDMARK = "galaxy.discovery/1";
    static final String TRAIN = "galaxy.ability/1";
    private static final int MENU = menu_info_types.SERVER_MENU41;

    static Entry station(obj_id host, obj_id player)
    {
        Entry e = binding(host, "field", FIT, CREDIT, LANDMARK, TRAIN);
        if (e == null || !atConsole(player, host) || !hasScript(host, SCRIPT) || !hasScript(player, ACTOR))
            return null;
        if (TRAIN.equals(e.capability))
        {
            // This object path is deliberately restricted to the installed NPC itself.
            if (!isNpcCreature(host) || isPlayer(host) || isDead(host) || isIncapacitated(host) || isInvulnerable(host)
                || isIdValid(getMaster(host)) || !java.util.Arrays.asList(e.list("modes")).contains("pve"))
                return null;
        }
        else if (isMob(host) || !isObjectPersisted(host))
            return null;
        if (LANDMARK.equals(e.capability) && host.getValue() != e.number("destination"))
            return null;
        return e;
    }

    private static String label(Entry e)
    {
        if (FIT.equals(e.capability))
            return "Check character fitting";
        if (CREDIT.equals(e.capability))
            return "Review collection credit";
        if (LANDMARK.equals(e.capability))
            return "Record landmark";
        return "Train with " + e.value("action");
    }

    private static String prompt(Entry e)
    {
        if (FIT.equals(e.capability))
            return "Check this character's current body, appearance and equipment. Your saved appearance will stay unchanged.";
        if (CREDIT.equals(e.capability))
            return "Check " + e.value("track") + " progress and apply the " + e.value("milestone")
                + " collection credit if you qualify. This character can earn it once.";
        if (LANDMARK.equals(e.capability))
            return "Record " + e.value("location") + " in your datapad and claim its collection credit."
                + " This uses a personal waypoint slot.";
        return "Attack this training NPC with " + e.value("action")
            + "? This is a real combat action. Normal costs, cooldowns and combat consequences apply.";
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry e = station(self, player);
        offerMenu(e, self, player, menu, MENU, e == null ? "" : label(e));
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != MENU)
            return SCRIPT_CONTINUE;
        Entry e = station(self, player);
        if (!chose(e, self, player, item))
            return SCRIPT_CONTINUE;
        // The player script owns the response. No grant is dispatched by the station.
        int page = sui.msgbox(player, player, prompt(e), sui.OK_CANCEL, label(e), "outpostFieldDecision");
        if (page >= 0)
            sui.setAssociateRange(player, page, self);
        remember(e, self, player, page, "field", "");
        return SCRIPT_CONTINUE;
    }
}
