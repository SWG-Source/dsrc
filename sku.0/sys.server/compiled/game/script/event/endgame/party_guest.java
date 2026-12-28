package script.event.endgame;

import script.dictionary;
import script.library.ai_lib;
import script.library.create;
import script.library.holiday;
import script.library.utils;
import script.location;
import script.obj_id;
import script.string_id;

public class party_guest extends script.base_script
{
    private static final String GUEST = "endgame.partyGuest";

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        // The universe event can reach the buildout before the freeze is recorded.
        if (!utils.hasScriptVar(self, GUEST) && !hasMessageTo(self, "placeGuest"))
        {
            messageTo(self, "placeGuest", null, 1, false);
        }
        return SCRIPT_CONTINUE;
    }

    public int placeGuest(obj_id self, dictionary params) throws InterruptedException
    {
        if (!holiday.isEndgameActive() || utils.hasScriptVar(self, GUEST))
        {
            return SCRIPT_CONTINUE;
        }
        int stage = holiday.getEndgameStage();
        if (stage != holiday.ENDGAME_STAGE_SCORE_FREEZE && stage != holiday.ENDGAME_STAGE_RESTART)
        {
            messageTo(self, "placeGuest", null, 1, false);
            return SCRIPT_CONTINUE;
        }
        String name = getStringObjVar(self, "guest");
        location here = getLocation(self);
        here.y = getHeightAtLocation(here.x, here.z);
        obj_id guest;
        if ("eow_boba_fett_combat".equals(name))
        {
            // Only the event combat profile belongs here. Never fall back to the palace NPC.
            if (dataTableSearchColumnForString(name, "creatureName", create.CREATURE_TABLE) < 0)
            {
                return SCRIPT_CONTINUE;
            }
            guest = create.object(name, here);
        }
        else if ("jabba_the_hutt".equals(name) || "bib_fortuna".equals(name))
        {
            // The regular Jabba and Bib creature rows attach palace or city conversations.
            guest = create.staticObject("object/mobile/" + name + ".iff", here);
        }
        else
        {
            // Performers use their named profiles without the throne-room respawn scripts.
            guest = create.staticObject(name, here);
        }
        if (isIdValid(guest))
        {
            utils.setScriptVar(self, GUEST, guest);
            setYaw(guest, getYaw(self));
            ai_lib.setDefaultCalmBehavior(guest, ai_lib.BEHAVIOR_SENTINEL);
            if (!"eow_boba_fett_combat".equals(name))
            {
                setName(guest, "");
                setName(guest, new string_id("mob/creature_names", name));
            }
            if ("jabba_the_hutt".equals(name))
            {
                attachScript(guest, "conversation.eow_jabba");
            }
            else if ("bib_fortuna".equals(name))
            {
                attachScript(guest, "conversation.eow_bib");
            }
            else if ("oola".equals(name))
            {
                setAnimationMood(guest, "themepark_oola");
            }
            else if ("sy_snootles".equals(name))
            {
                setAnimationMood(guest, "themepark_sy_snootles");
            }
            else if ("max_rebo".equals(name))
            {
                setAnimationMood(guest, "themepark_music_3");
            }
            else if ("droopy_mccool".equals(name))
            {
                obj_id horn = createObject("object/tangible/instrument/kloo_horn.iff", guest, "");
                if (isIdValid(horn))
                {
                    equip(horn, guest);
                }
                setAnimationMood(guest, "themepark_music_3");
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        return removeGuest(self);
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        return removeGuest(self);
    }

    private int removeGuest(obj_id self) throws InterruptedException
    {
        obj_id guest = utils.getObjIdScriptVar(self, GUEST);
        if (isIdValid(guest) && exists(guest))
        {
            destroyObject(guest);
        }
        utils.removeScriptVar(self, GUEST);
        return SCRIPT_CONTINUE;
    }
}
