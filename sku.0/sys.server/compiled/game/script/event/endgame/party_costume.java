package script.event.endgame;

import script.dictionary;
import script.library.buff;
import script.library.holiday;
import script.library.utils;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.string_id;

import java.util.concurrent.ThreadLocalRandom;

public class party_costume extends script.base_script
{
    private static final String SCRIPT = "event.endgame.party_costume";
    private static final String TABLE = "datatables/event/costume.iff";
    private static final int FIRST = 29;
    private static final int LAST = 50;
    private static final String ROOT = "endgamePartyCostume";
    private static final String INDEX = ROOT + ".index";
    private static final String FREEZE = ROOT + ".freeze";
    private static final String APPLYING = ROOT + ".applying";

    // A new score freeze starts a new party, even if the visitor missed the stop while offline.
    public static int currentParty() throws InterruptedException
    {
        if (!holiday.isEndgameActive())
        {
            return -1;
        }
        int stage = holiday.getEndgameStage();
        obj_id state = holiday.getEndgameStateObject();
        if ((stage != holiday.ENDGAME_STAGE_SCORE_FREEZE && stage != holiday.ENDGAME_STAGE_RESTART)
                || !isIdValid(state) || !hasObjVar(state, holiday.ENDGAME_FREEZE_TIME_OBJVAR))
        {
            return -1;
        }
        return getIntObjVar(state, holiday.ENDGAME_FREEZE_TIME_OBJVAR);
    }

    public static boolean wearing(obj_id player) throws InterruptedException
    {
        return hasObjVar(player, INDEX);
    }

    public static boolean conflict(obj_id player) throws InterruptedException
    {
        return buff.getBuffOnTargetFromGroup(player, "shapechange") != 0
                || (!wearing(player) && getState(player, STATE_DISGUISE) > 0);
    }

    private static boolean apply(obj_id player, int index) throws InterruptedException
    {
        if (index < FIRST || index > LAST)
        {
            return false;
        }
        int row = dataTableSearchColumnForInt(index, "INDEX", TABLE);
        String template = row < 0 ? null : dataTableGetString(TABLE, row, "APPEARANCE");
        if (template == null || template.isEmpty() || "none".equals(template))
        {
            return false;
        }
        utils.setScriptVar(player, APPLYING, true);
        try
        {
            setObjectAppearance(player, template);
            // OnChangedAppearance acknowledges the switch, including a change between two disguises.
            return !utils.hasScriptVar(player, APPLYING);
        }
        finally
        {
            utils.removeScriptVar(player, APPLYING);
        }
    }

    public static boolean change(obj_id player) throws InterruptedException
    {
        int party = currentParty();
        if (party < 0 || conflict(player))
        {
            return false;
        }
        if (wearing(player) && getIntObjVar(player, FREEZE) != party)
        {
            removeCostume(player);
        }
        int old = wearing(player) ? getIntObjVar(player, INDEX) : 0;
        // Draw from 21 slots on a return visit and skip the occupied slot.
        boolean exclude = old >= FIRST && old <= LAST;
        int next = ThreadLocalRandom.current().nextInt(FIRST, exclude ? LAST : LAST + 1);
        if (exclude && next >= old)
        {
            ++next;
        }
        if (!hasScript(player, SCRIPT) && attachScript(player, SCRIPT) == SCRIPT_OVERRIDE)
        {
            return false;
        }
        if (!apply(player, next))
        {
            if (!wearing(player))
            {
                detachScript(player, SCRIPT);
            }
            return false;
        }
        setObjVar(player, INDEX, next);
        setObjVar(player, FREEZE, party);
        scheduleCheck(player);
        return true;
    }

    private static void forget(obj_id player) throws InterruptedException
    {
        removeObjVar(player, ROOT);
        detachScript(player, SCRIPT);
    }

    public static void removeCostume(obj_id player) throws InterruptedException
    {
        if (wearing(player))
        {
            if (buff.getBuffOnTargetFromGroup(player, "shapechange") == 0)
            {
                revertObjectAppearance(player);
            }
            forget(player);
        }
    }

    public int OnChangedAppearance(obj_id self, obj_id target) throws InterruptedException
    {
        // A different service replaced the appearance. Never revert its work on party stop.
        if (utils.hasScriptVar(self, APPLYING))
        {
            utils.removeScriptVar(self, APPLYING);
        }
        else if (wearing(self))
        {
            forget(self);
        }
        return SCRIPT_CONTINUE;
    }

    private static void scheduleCheck(obj_id player) throws InterruptedException
    {
        if (!hasMessageTo(player, "checkPartyCostume"))
        {
            messageTo(player, "checkPartyCostume", null, 5.0f, false);
        }
    }

    public int checkPartyCostume(obj_id self, dictionary params) throws InterruptedException
    {
        if (!wearing(self))
        {
            return SCRIPT_CONTINUE;
        }
        if (conflict(self))
        {
            forget(self);
        }
        else if (!hasObjVar(self, FREEZE) || getIntObjVar(self, FREEZE) != currentParty())
        {
            removeCostume(self);
        }
        else
        {
            if (isInWorld(self) && getState(self, STATE_DISGUISE) == 0)
            {
                apply(self, getIntObjVar(self, INDEX));
            }
            scheduleCheck(self);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        scheduleCheck(self);
        return SCRIPT_CONTINUE;
    }

    public int OnLogin(obj_id self) throws InterruptedException
    {
        return checkPartyCostume(self, null);
    }

    public int OnNewbieTutorialResponse(obj_id self, String action) throws InterruptedException
    {
        // base_player clears non-buff disguises on clientReady. Restore only this replay's selection afterwards.
        if ("clientReady".equals(action))
        {
            messageTo(self, "checkPartyCostume", null, 0.0f, false);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (self.equals(player) && wearing(self))
        {
            int root = menu.addRootMenu(menu_info_types.SERVER_MENU45, new string_id("wearables_name", "default_costume"));
            menu.addSubMenu(root, menu_info_types.SERVER_MENU46, new string_id("ui", "remove"));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (self.equals(player) && item == menu_info_types.SERVER_MENU46)
        {
            removeCostume(self);
        }
        return SCRIPT_CONTINUE;
    }
}
