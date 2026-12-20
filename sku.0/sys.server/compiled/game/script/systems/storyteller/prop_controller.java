package script.systems.storyteller;

import script.*;
import script.library.holiday;
import script.library.storyteller;
import script.library.trial;
import script.library.utils;

public class prop_controller extends script.base_script
{
    static final String DECORATION_EVENT = "storytellerDecorationEvent";
    static final String MOON_FESTIVAL = "halloween";
    static final String EMPIRE_DAY = "empireday_ceremony";

    static final String LIFE_DAY = "lifeday";
    static final String LIFE_DAY_TREE_SLOT = "col_lifeday_tree_tracking_";
    static final int[] LIFE_DAY_YEARS = {2010, 2011};
    static final String LOVE_DAY = "loveday";

    private boolean isLoveDayDecoration(obj_id prop) throws InterruptedException
    {
        return hasObjVar(prop, DECORATION_EVENT) && LOVE_DAY.equals(getStringObjVar(prop, DECORATION_EVENT));
    }

    // GU19.6: Festival of Love decorations stay up until the festival ends. The only device is the 2011 reward.
    public int checkLoveDayDecoration(obj_id self, dictionary params) throws InterruptedException
    {
        if (isLoveDayDecoration(self))
        {
            if (holiday.isLoveDayYear(2011))
            {
                messageTo(self, "checkLoveDayDecoration", null, 600, false);
            }
            else
            {
                trial.cleanupObject(self);
            }
        }
        return SCRIPT_CONTINUE;
    }

    private boolean keepLifeDayDecoration(obj_id prop, boolean initializing) throws InterruptedException
    {
        if (!hasObjVar(prop, DECORATION_EVENT))
        {
            return false;
        }
        String mark = getStringObjVar(prop, DECORATION_EVENT);
        for (int year : LIFE_DAY_YEARS)
        {
            if ((LIFE_DAY.equals(mark) || (LIFE_DAY_TREE_SLOT + year).equals(mark))
                    && (initializing ? holiday.isLifeDayConfigured(year) : holiday.isLifeDayYear(year)))
            {
                return true;
            }
        }
        return false;
    }

    private boolean isEmpireDayDecoration(obj_id prop) throws InterruptedException
    {
        return hasObjVar(prop, DECORATION_EVENT) && EMPIRE_DAY.equals(getStringObjVar(prop, DECORATION_EVENT));
    }

    public int checkEmpireDayDecoration(obj_id self, dictionary params) throws InterruptedException
    {
        if (isEmpireDayDecoration(self))
        {
            if (holiday.isEmpireDayYear(2011))
            {
                messageTo(self, "checkEmpireDayDecoration", null, 600, false);
            }
            else
            {
                trial.cleanupObject(self);
            }
        }
        return SCRIPT_CONTINUE;
    }

    private boolean isMoonFestivalDecoration(obj_id prop) throws InterruptedException
    {
        return hasObjVar(prop, DECORATION_EVENT) && MOON_FESTIVAL.equals(getStringObjVar(prop, DECORATION_EVENT));
    }

    // GU18.4: festival decorations expire when the festival ends, even with ordinary time left.
    public int checkMoonFestivalDecoration(obj_id self, dictionary params) throws InterruptedException
    {
        if (isMoonFestivalDecoration(self))
        {
            if (holiday.isMoonFestivalActive(2010) || holiday.isMoonFestivalActive(2011))
            {
                messageTo(self, "checkMoonFestivalDecoration", null, 600, false);
            }
            else
            {
                trial.cleanupObject(self);
            }
        }
        return SCRIPT_CONTINUE;
    }

    public prop_controller()
    {
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        setObjVar(self, "storytellerCreationTime", getGameTime());
        utils.setScriptVar(self, "storytellerOnAttachFired", true);
        messageTo(self, "startPropSetup", null, 1, false);
        checkBonusCleanupTime(self);
        return SCRIPT_CONTINUE;
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        messageTo(self, "handleStorytellerPropInitialize", null, 5, false);
        return SCRIPT_CONTINUE;
    }
    public int OnAboutToBeTransferred(obj_id self, obj_id destContainer, obj_id transferer) throws InterruptedException
    {
        if (isPlayer(getContainedBy(destContainer)))
        {
            return SCRIPT_OVERRIDE;
        }
        return SCRIPT_CONTINUE;
    }
    public int handleStorytellerPropInitialize(obj_id self, dictionary params) throws InterruptedException
    {
        if (isEmpireDayDecoration(self) && !utils.hasScriptVar(self, "storytellerOnAttachFired"))
        {
            // Wait for holiday_controller's attach/start callback after a restart.
            float delay = holiday.isEmpireDayConfigured(2011) ? holiday.EMPIRE_DAY_EVENT_START_DELAY + 100 : 1;
            messageTo(self, "checkEmpireDayDecoration", null, delay, false);
            return SCRIPT_CONTINUE;
        }
        if (isMoonFestivalDecoration(self) && !utils.hasScriptVar(self, "storytellerOnAttachFired"))
        {
            // A restored decoration can load before holiday_controller starts the event (600s/720s).
            float delay = (holiday.isMoonFestivalConfigured(2010) || holiday.isMoonFestivalConfigured(2011)) ? 720 : 1;
            messageTo(self, "checkMoonFestivalDecoration", null, delay, false);
            return SCRIPT_CONTINUE;
        }
        if (isLoveDayDecoration(self) && !utils.hasScriptVar(self, "storytellerOnAttachFired"))
        {
            // Love Day starts at 615s on initialization or 735s on attach.
            float delay = holiday.getLoveDayYear() != null && holiday.isLoveDaySelected(2011) ? 735 : 1;
            messageTo(self, "checkLoveDayDecoration", null, delay, false);
            return SCRIPT_CONTINUE;
        }
        if (!hasObjVar(self, "eventTeamCleaupOverride") && !utils.hasScriptVar(self, "storytellerOnAttachFired"))
        {
            if (hasObjVar(self, "storytellerCreationTime"))
            {
                int storytellerCreationTime = getIntObjVar(self, "storytellerCreationTime");
                int remaining = storytellerCreationTime + getStandardCleanupTime(self) - getGameTime();
                if (keepLifeDayDecoration(self, true))
                {
                    // Life Day starts at 610s on initialization or 730s on attach.
                    remaining = Math.max(remaining, 730);
                }
                messageTo(self, "prepCleanupProp", null, Math.max(1, remaining), false);
            }
            else 
            {
                setObjVar(self, "storytellerCreationTime", getGameTime());
                messageTo(self, "startPropSetup", null, 1, false);
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int startPropSetup(obj_id self, dictionary params) throws InterruptedException
    {
        setupProp();
        return SCRIPT_CONTINUE;
    }
    public void setupProp() throws InterruptedException
    {
        obj_id self = getSelf();
        if (!hasObjVar(self, "eventTeamCleaupOverride"))
        {
            int cleanup_time = getStandardCleanupTime(self);
            messageTo(self, "prepCleanupProp", null, cleanup_time, false);
        }
        return;
    }
    public int getStandardCleanupTime(obj_id prop_controller) throws InterruptedException
    {
        if (hasObjVar(prop_controller, "storytellerCleanUpTime"))
        {
            int cleanUpTime = getIntObjVar(prop_controller, "storytellerCleanUpTime");
            return cleanUpTime;
        }
        return storyteller.DEFAULT_PROP_CLEANUP_TIME;
    }
    public int cleanupProp(obj_id self, dictionary params) throws InterruptedException
    {
        trial.cleanupObject(self);
        return SCRIPT_CONTINUE;
    }
    public int prepCleanupProp(obj_id self, dictionary params) throws InterruptedException
    {
        if (isEmpireDayDecoration(self) || isMoonFestivalDecoration(self) || isLoveDayDecoration(self))
        {
            // The event timer owns expiration even if the ordinary lifetime is longer.
            return SCRIPT_CONTINUE;
        }
        // Only defer ordinary expiration. Explicit removal and destruction still clean up immediately.
        if (keepLifeDayDecoration(self, false))
        {
            messageTo(self, "prepCleanupProp", null, 600, false);
            return SCRIPT_CONTINUE;
        }
        storyteller.confirmCleanuptime(self);
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        obj_id myStorytellerId = getObjIdObjVar(self, "storytellerid");
        if (myStorytellerId == player || myStorytellerId == utils.getObjIdScriptVar(player, "storytellerAssistant") || isGod(player))
        {
            mi.addRootMenu(menu_info_types.SERVER_MENU1, new string_id("storyteller", "destroy_prop"));
            if (hasObjVar(self, storyteller.EFFECT_ACTIVE_OBJVAR))
            {
                mi.addRootMenu(menu_info_types.SERVER_MENU2, new string_id("storyteller", "remove_persisted_effect"));
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        obj_id myStorytellerId = getObjIdObjVar(self, "storytellerid");
        if (myStorytellerId == player || myStorytellerId == utils.getObjIdScriptVar(player, "storytellerAssistant") || isGod(player))
        {
            if (item == menu_info_types.SERVER_MENU1)
            {
                trial.cleanupObject(self);
            }
            else if (item == menu_info_types.SERVER_MENU2)
            {
                storyteller.removeStorytellerPersistedEffect(self);
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int handleRemoveStorytellerPersistedEffect(obj_id self, dictionary params) throws InterruptedException
    {
        storyteller.removeStorytellerPersistedEffect(self);
        return SCRIPT_CONTINUE;
    }
    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] attribs) throws InterruptedException
    {
        int idx = utils.getValidAttributeIndex(names);
        if (idx == -1)
        {
            return SCRIPT_CONTINUE;
        }
        obj_id myStorytellerId = getObjIdObjVar(self, "storytellerid");
        if ((myStorytellerId == player || myStorytellerId == utils.getObjIdScriptVar(player, "storytellerAssistant") || isGod(player)))
        {
            if (hasObjVar(self, "storytellerCreationTime") && !isMoonFestivalDecoration(self)
                    && !isEmpireDayDecoration(self) && !keepLifeDayDecoration(self, false)
                    && !isLoveDayDecoration(self))
            {
                int storytellerCreationTime = getIntObjVar(self, "storytellerCreationTime");
                int timeRemaining = storytellerCreationTime + getStandardCleanupTime(self) - getGameTime();
                names[idx] = "storyteller_time_remaining";
                attribs[idx] = utils.formatTimeVerbose(timeRemaining);
                idx++;
                if (idx >= names.length)
                {
                    return SCRIPT_CONTINUE;
                }
            }
        }
        if (hasObjVar(self, "storytellerName"))
        {
            String storytellerName = getStringObjVar(self, "storytellerName");
            if (storytellerName != null && storytellerName.length() > 0)
            {
                names[idx] = "storyteller_prop_owner";
                attribs[idx] = storytellerName;
                idx++;
                if (idx >= names.length)
                {
                    return SCRIPT_CONTINUE;
                }
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnObjectDisabled(obj_id self, obj_id killer) throws InterruptedException
    {
        location death = getLocation(self);
        playClientEffectObj(killer, "clienteffect/combat_explosion_lair_large.cef", self, "");
        playClientEffectLoc(killer, "clienteffect/combat_explosion_lair_large.cef", death, 0);
        setInvulnerable(self, true);
        messageTo(self, "cleanupProp", null, 1.0f, false);
        return SCRIPT_CONTINUE;
    }
    public int OnObjectDamaged(obj_id self, obj_id attacker, obj_id weapon, int damage) throws InterruptedException
    {
        return SCRIPT_CONTINUE;
    }
    public int effectManager(obj_id self, dictionary params) throws InterruptedException
    {
        removeObjVar(self, "playingEffect");
        return SCRIPT_CONTINUE;
    }
    public int handleBlueprintElevation(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || params.isEmpty())
        {
            return SCRIPT_CONTINUE;
        }
        storyteller.handleBlueprintObjectElevation(self, params);
        return SCRIPT_CONTINUE;
    }
    public void checkBonusCleanupTime(obj_id prop_controller) throws InterruptedException
    {
        storyteller.calculatePropBonusExistTime(prop_controller);
    }
    public int st_receivedCityResponse(obj_id self, dictionary params) throws InterruptedException
    {
        storyteller.setBonusExistTime(self);
        return SCRIPT_CONTINUE;
    }
}
