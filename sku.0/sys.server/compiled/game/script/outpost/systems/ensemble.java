package script.outpost.systems;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_release;
import script.library.outpost_systems_community;
import script.library.outpost_systems_menu;

/** A dedicated stage sign. A stale join action can never withdraw a performer. */
public class ensemble extends outpost_systems_menu
{
    private static final String ENTRY = "outpost.systems.activityId";
    private static final int JOIN = menu_info_types.SERVER_MENU43;
    private static final int LEAVE = menu_info_types.SERVER_MENU44;

    private static boolean installed(obj_id host, String id)
    {
        return outpost_release.has(id, "galaxy.social/1")
            && outpost_release.require(id, "galaxy.social/1").fingerprint
                .equals(getStringObjVar(host, "outpost.systems.activityPin"));
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        outpost_release.Entry e = binding(self, "activity", "galaxy.social/1");
        if (e != null && self.getValue() == e.number("activity") && atConsole(player, self))
        {
            boolean joined = outpost_systems_community.participating(e.id, self, player);
            offerMenu(e, self, player, menu, joined ? LEAVE : JOIN,
                joined ? "Leave performance cues" : "Join performance cues");
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != JOIN && item != LEAVE)
            return SCRIPT_CONTINUE;
        outpost_release.Entry e = binding(self, "activity", "galaxy.social/1");
        if (!chose(e, self, player, item) || !atConsole(player, self))
            return SCRIPT_CONTINUE;
        boolean applied = outpost_systems_community.social(e.id, self, player, null, item == JOIN);
        if (item == LEAVE)
            tell(player, applied ? "You left the cue group. Your performance can continue."
                : "The group could not update. Check the sign again.");
        else
            tell(player, applied ? "You joined the cue group. Stay in range and keep performing."
                : "No matching role is available. Check the range and your current dance or music.");
        return SCRIPT_CONTINUE;
    }

    public int outpostCue(obj_id self, dictionary data) throws InterruptedException
    {
        String id = getStringObjVar(self, ENTRY);
        if (data != null && installed(self, id))
            outpost_systems_community.cue(id, self, data.getString("cue"));
        return SCRIPT_CONTINUE;
    }
}
