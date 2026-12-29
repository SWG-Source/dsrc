package script.event;

import script.dictionary;
import script.library.holiday;
import script.library.utils;
import script.obj_id;

public class holiday_controller extends script.base_script
{
    public holiday_controller()
    {
    }
    private static final String ENDGAME_START_PENDING = "endgameStartPending";
    private static final String ENDGAME_START_GENERATION = "endgameStartGeneration";

    private void scheduleEndgameStart(obj_id self, float delay) throws InterruptedException
    {
        // Reconcile a saved circle before the delayed holiday startup.
        if (!holiday.syncEndgameEndorPvp() && !hasMessageTo(self, "syncEndgameLayout"))
        {
            messageTo(self, "syncEndgameLayout", null, 5.0f, false);
        }
        dictionary params = new dictionary();
        params.put(ENDGAME_START_GENERATION, utils.getIntScriptVar(self, ENDGAME_START_GENERATION));
        messageTo(self, "endgameServerStart", params, delay, false);
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        CustomerServiceLog("holidayEvent", "holiday_controller.OnInitialize planet initialized, holiday controller called.");
        messageTo(self, "halloweenServerStart", null, 600.0f, false);
        messageTo(self, "lifedayServerStart", null, 610.0f, false);
        messageTo(self, "lovedayServerStart", null, 615.0f, false);
        messageTo(self, "empiredayServerStart", null, holiday.EMPIRE_DAY_EVENT_START_DELAY, false);
        scheduleEndgameStart(self, holiday.ENDGAME_EVENT_START_DELAY);
        return SCRIPT_CONTINUE;
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        messageTo(self, "halloweenServerStart", null, 720.0f, false);
        messageTo(self, "lifedayServerStart", null, 730.0f, false);
        messageTo(self, "lovedayServerStart", null, 735.0f, false);
        messageTo(self, "empiredayServerStart", null, (holiday.EMPIRE_DAY_EVENT_START_DELAY + 100), false);
        scheduleEndgameStart(self, holiday.ENDGAME_EVENT_START_DELAY + 100);
        return SCRIPT_CONTINUE;
    }
    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] attribs) throws InterruptedException
    {
        int idx = utils.getValidAttributeIndex(names);
        if (idx == -1)
        {
            return SCRIPT_CONTINUE;
        }
        if (!isGod(player))
        {
            return SCRIPT_CONTINUE;
        }
        if (holiday.getMoonFestivalYear() != null)
        {
            names[idx] = "holiday_event";
            attribs[idx] = "Halloween Event Running = True";
            idx++;
        }
        else 
        {
            names[idx] = "holiday_event";
            attribs[idx] = "Halloween Event Running = False";
            idx++;
        }
        if (holiday.getLifeDayYear() != null)
        {
            names[idx] = "holiday_event";
            attribs[idx] = "Life Day Event Running = True";
            idx++;
        }
        else 
        {
            names[idx] = "holiday_event";
            attribs[idx] = "Life Day Event Running = False";
            idx++;
        }
        if (holiday.getLoveDayYear() != null)
        {
            names[idx] = "holiday_event";
            attribs[idx] = "Love Day Event Running = True";
            idx++;
        }
        else 
        {
            names[idx] = "holiday_event";
            attribs[idx] = "Love Day Event Running = False";
            idx++;
        }
        if (holiday.getEmpireDayYear() != null)
        {
            names[idx] = "holiday_event";
            attribs[idx] = "Empire Day Event Running = True";
            idx++;
        }
        else 
        {
            names[idx] = "holiday_event";
            attribs[idx] = "Empire Day Event Running = False";
            idx++;
        }
        names[idx] = "holiday_event";
        if (!holiday.isEndgameActive())
        {
            attribs[idx] = holiday.isEndgameEnabled() ? "Endgame Event Running = False (enabled, not started)" : "Endgame Event Running = False";
        }
        else
        {
            attribs[idx] = holiday.isEndgameRestartStage() ? "Endgame Event Running = True (restart stage)" : "Endgame Event Running = True (score freeze stage)";
        }
        return SCRIPT_CONTINUE;
    }
    public int OnHearSpeech(obj_id self, obj_id speaker, String text) throws InterruptedException
    {
        if (!isGod(speaker))
        {
            return SCRIPT_CONTINUE;
        }

        String universeWideEvents = getCurrentUniverseWideEvents();
        int halloween = ("," + universeWideEvents + ",").indexOf(",halloween,");
        String halloweenRunning = getConfigSetting("GameServer", "halloween");
        int lifeday = ("," + universeWideEvents + ",").indexOf(",lifeday,");
        String lifedayRunning = getConfigSetting("GameServer", "lifeday");
        int loveday = ("," + universeWideEvents + ",").indexOf(",loveday,");
        String lovedayRunning = getConfigSetting("GameServer", "loveday");
        int empireday = ("," + universeWideEvents + ",").indexOf(",empireday_ceremony,");
        String empiredayRunning = getConfigSetting("GameServer", "empireday_ceremony");
        int endgame = ("," + universeWideEvents + ",").indexOf("," + holiday.ENDGAME_EVENT + ",");
        String endgameRunning = getConfigSetting("GameServer", "endgame");

        switch (text) {
            case "halloweenStart":
                startSelectedHolidayEvent(speaker, "halloween", holiday.getMoonFestivalYear(), halloweenRunning, halloween, false);
                return SCRIPT_OVERRIDE;
            case "halloweenStop":
                stopSelectedHolidayEvent(speaker, "halloween", holiday.getMoonFestivalYear(), halloweenRunning, halloween);
                return SCRIPT_OVERRIDE;
            case "halloweenStartForReals":
                startSelectedHolidayEvent(speaker, "halloween", holiday.getMoonFestivalYear(), halloweenRunning, halloween, true);
                return SCRIPT_OVERRIDE;
            case "halloweenStopForReals":
                stopHolidayEventForReals(speaker, "halloween");
                return SCRIPT_OVERRIDE;
            case "lifedayStart":
                startSelectedHolidayEvent(speaker, "lifeday", holiday.getLifeDayYear(), lifedayRunning, lifeday, false);
                return SCRIPT_OVERRIDE;
            case "lifedayStop":
                stopSelectedHolidayEvent(speaker, "lifeday", holiday.getLifeDayYear(), lifedayRunning, lifeday);
                return SCRIPT_OVERRIDE;
            case "lifedayStartForReals":
                startSelectedHolidayEvent(speaker, "lifeday", holiday.getLifeDayYear(), lifedayRunning, lifeday, true);
                return SCRIPT_OVERRIDE;
            case "lifedayStopForReals":
                stopHolidayEventForReals(speaker, "lifeday");
                return SCRIPT_OVERRIDE;
            case "lovedayStart":
                startSelectedHolidayEvent(speaker, "loveday", holiday.getLoveDayYear(), lovedayRunning, loveday, false);
                return SCRIPT_OVERRIDE;
            case "lovedayStop":
                stopSelectedHolidayEvent(speaker, "loveday", holiday.getLoveDayYear(), lovedayRunning, loveday);
                return SCRIPT_OVERRIDE;
            case "lovedayStartForReals":
                startSelectedHolidayEvent(speaker, "loveday", holiday.getLoveDayYear(), lovedayRunning, loveday, true);
                return SCRIPT_OVERRIDE;
            case "lovedayStopForReals":
                stopHolidayEventForReals(speaker, "loveday");
                return SCRIPT_OVERRIDE;
            case "empiredayStart":
                startSelectedHolidayEvent(speaker, "empireday_ceremony", holiday.getEmpireDayYear(), empiredayRunning, empireday, false);
                return SCRIPT_OVERRIDE;
            case "empiredayStop":
                stopSelectedHolidayEvent(speaker, "empireday_ceremony", holiday.getEmpireDayYear(), empiredayRunning, empireday);
                return SCRIPT_OVERRIDE;
            case "empiredayStartForReals":
                startSelectedHolidayEvent(speaker, "empireday_ceremony", holiday.getEmpireDayYear(), empiredayRunning, empireday, true);
                return SCRIPT_OVERRIDE;
            case "empiredayStopForReals":
                stopHolidayEventForReals(speaker, "empireday_ceremony");
                return SCRIPT_OVERRIDE;
            case "endgameStart":
                if (holiday.isEndgameEnabled())
                {
                    startHolidayEvent(speaker, holiday.ENDGAME_EVENT, endgameRunning, endgame);
                    beginEndgameReplay(self);
                }
                else
                {
                    sendSystemMessageTestingOnly(speaker, "Server config is not marked as endgame running");
                }
                return SCRIPT_OVERRIDE;
            case "endgameStop":
                if (!holiday.isEndgameEnabled())
                {
                    stopEndgameEvent(self, speaker);
                }
                else
                {
                    stopHolidayEvent(speaker, holiday.ENDGAME_EVENT, endgameRunning, endgame);
                }
                return SCRIPT_OVERRIDE;
            case "endgameStartForReals":
                if (holiday.isEndgameEnabled())
                {
                    startHolidayEventForReals(speaker, holiday.ENDGAME_EVENT, endgameRunning);
                    beginEndgameReplay(self);
                }
                return SCRIPT_OVERRIDE;
            case "endgameStopForReals":
                stopEndgameEvent(self, speaker);
                return SCRIPT_OVERRIDE;
            case "endgameRestartStage":
                startEndgameRestartStage(speaker);
                return SCRIPT_OVERRIDE;
        }
        return SCRIPT_CONTINUE;
    }

    // Make sure CSRs can't take the master object on a stroll down Amidala's Beach when they should be home doing their homework
    public int OnAboutToBeTransferred(obj_id self, obj_id destContainer, obj_id transferer) throws InterruptedException {
        sendSystemMessageTestingOnly(transferer, "You cannot move this item!");
        return SCRIPT_OVERRIDE;
    }

    private void startHolidayEvent(obj_id speaker, String holidayName, String holidayRunning, int holidayStatus) throws InterruptedException
    {
        if (holidayRunning == null)
        {
            sendSystemMessageTestingOnly(speaker, "Server config is not marked as " + holidayName + " running");
            return;
        }
        if (holidayRunning.equals("true") || holidayRunning.equals("1"))
        {
            if (holidayStatus > -1)
            {
                sendSystemMessageTestingOnly(speaker, "Server says that " + holidayName + " is already running. If you are sure that it's not, say " + holidayName + "StartForReals");
            }
            if (holidayStatus < 0)
            {
                sendSystemMessageTestingOnly(speaker, holidayName + " started.");
                startUniverseWideEvent(holidayName);
            }
        }
    }
    private void startHolidayEventForReals(obj_id speaker, String holidayName, String holidayRunning) throws InterruptedException
    {
        if (holidayRunning == null)
        {
            sendSystemMessageTestingOnly(speaker, "Server config is not marked as " + holidayName + " running");
            return;
        }
        if (holidayRunning.equals("true") || holidayRunning.equals("1"))
        {
            sendSystemMessageTestingOnly(speaker, holidayName + " started.");
            startUniverseWideEvent(holidayName);
        }
    }
    private void stopHolidayEvent(obj_id speaker, String holidayName, String holidayRunning, int holidayStatus) throws InterruptedException
    {
        if (holidayRunning != null && (holidayRunning.equals("true") || holidayRunning.equals("1")))
        {
            sendSystemMessageTestingOnly(speaker, "Server config is marked as " + holidayName + " running. If you are sure that it should not be running anyway, say " + holidayName + "StopForReals");
        }
        else if (holidayStatus < 0)
        {
            sendSystemMessageTestingOnly(speaker, holidayName + " is not running.");
        }
    }
    private void stopHolidayEventForReals(obj_id speaker, String holidayName) throws InterruptedException
    {
        stopHolidayUniverseEvent(speaker, holidayName);
    }
    // The dated holidays start only while the server config selects a documented year or all years
    // (holiday.getMoonFestivalYear, getLifeDayYear, getLoveDayYear, getEmpireDayYear).
    private void startSelectedHolidayEvent(obj_id speaker, String holidayName, String selectedYear, String holidayRunning, int holidayStatus, boolean forReals) throws InterruptedException
    {
        if (selectedYear == null)
        {
            sendSystemMessageTestingOnly(speaker, "Server config does not turn on " + holidayName + " with a documented year, so it was not started.");
            return;
        }
        if (forReals)
        {
            startHolidayEventForReals(speaker, holidayName, holidayRunning);
        }
        else
        {
            startHolidayEvent(speaker, holidayName, holidayRunning, holidayStatus);
        }
    }
    // Without a valid year selection a running event is stopped at once. With one, the ordinary stop only warns.
    private void stopSelectedHolidayEvent(obj_id speaker, String holidayName, String selectedYear, String holidayRunning, int holidayStatus) throws InterruptedException
    {
        if (selectedYear == null)
        {
            stopHolidayUniverseEvent(speaker, holidayName);
            return;
        }
        stopHolidayEvent(speaker, holidayName, holidayRunning, holidayStatus);
    }
    private boolean stopHolidayUniverseEvent(obj_id speaker, String holidayName) throws InterruptedException
    {
        if (!holiday.isUniverseEventRunning(holidayName))
        {
            if (isIdValid(speaker))
            {
                sendSystemMessageTestingOnly(speaker, holidayName + " is not running.");
            }
            return false;
        }
        stopUniverseWideEvent(holidayName);
        if (isIdValid(speaker))
        {
            sendSystemMessageTestingOnly(speaker, holidayName + " stopped.");
        }
        return true;
    }
    // Stopping the endgame holiday also clears its stage, so a replay starts again at the score freeze.
    private void stopEndgameEvent(obj_id self, obj_id speaker) throws InterruptedException
    {
        // An owner stop supersedes startup callbacks already queued by initialize or attach.
        if (isIdValid(speaker))
        {
            utils.setScriptVar(self, ENDGAME_START_GENERATION, utils.getIntScriptVar(self, ENDGAME_START_GENERATION) + 1);
        }
        utils.removeScriptVar(self, ENDGAME_START_PENDING);
        holiday.clearEndgameState();
        if (!stopHolidayUniverseEvent(speaker, holiday.ENDGAME_EVENT))
        {
            // A forwarded start may still be in flight. The planet ignores an absent event.
            stopUniverseWideEvent(holiday.ENDGAME_EVENT);
        }
    }
    // A new replay begins at the score-freeze stage. A replay already in progress, including one resumed
    // after a restart, keeps its stage. Called right after starting the universe event, which may reach the
    // Tatooine planet object's authoritative server a moment later, so only the setting is checked here.
    private void beginEndgameReplay(obj_id self) throws InterruptedException
    {
        if (holiday.isEndgameEnabled() && holiday.beginEndgameReplay())
        {
            CustomerServiceLog("holidayEvent", "holiday_controller.beginEndgameReplay score-freeze stage started.");
            holiday.freezeEndgameResult();
        }
        syncEndgameLayout(self, null);
        // Forwarding a start does not confirm delivery to the planet authority.
        // Remember only our unacknowledged start, never an observed event.
        if (holiday.getEndgameStage() == holiday.ENDGAME_STAGE_RESTART && !holiday.isUniverseEventRunning(holiday.ENDGAME_EVENT))
        {
            utils.setScriptVar(self, ENDGAME_START_PENDING, 1);
        }
    }
    private void startEndgameRestartStage(obj_id speaker) throws InterruptedException
    {
        if (!holiday.isEndgameActive())
        {
            sendSystemMessageTestingOnly(speaker, "The endgame holiday must be enabled and running before the restart stage can begin.");
            return;
        }
        if (holiday.getEndgameStage() == holiday.ENDGAME_STAGE_RESTART)
        {
            sendSystemMessageTestingOnly(speaker, "The endgame restart stage is already running.");
            return;
        }
        if (!holiday.beginEndgameRestartStage())
        {
            sendSystemMessageTestingOnly(speaker, "The endgame restart stage could not start.");
            return;
        }
        CustomerServiceLog("holidayEvent", "holiday_controller.startEndgameRestartStage restart stage started by " + speaker);
        sendSystemMessageTestingOnly(speaker, "endgame restart stage started.");
    }
    public int halloweenServerStart(obj_id self, dictionary params) throws InterruptedException
    {
        CustomerServiceLog("holidayEvent", "holiday_controller.halloweenServerStart Halloween event handler called.");
        String halloweenString = getCurrentUniverseWideEvents();
        int halloween = ("," + halloweenString + ",").indexOf(",halloween,");
        String halloweenRunning = getConfigSetting("GameServer", "halloween");
        CustomerServiceLog("holidayEvent", "holiday_controller.halloweenServerStart halloweenString: " + halloweenString + " halloween: " + halloween + " halloweenRunning: " + halloweenRunning + " halloweenYear: " + getConfigSetting("GameServer", "halloweenYear"));
        if (holiday.getMoonFestivalYear() == null)
        {
            CustomerServiceLog("holidayEvent", "holiday_controller.halloweenServerStart Halloween event is either not running, not in the server configs or has no documented halloweenYear.");
            if (halloween > -1)
            {
                stopHolidayUniverseEvent(null, "halloween");
            }
        }
        else if (halloween < 0)
        {
            if (!startUniverseWideEvent("halloween"))
            {
                CustomerServiceLog("holidayEvent", "holiday_controller.halloweenServerStart startUniverseWideEvent reports FAILURE to start universe wide event.");
            }
            else 
            {
                CustomerServiceLog("holidayEvent", "holiday_controller.halloweenServerStart startUniverseWideEvent reports SUCCESS starting universe wide event.");
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int lifedayServerStart(obj_id self, dictionary params) throws InterruptedException
    {
        CustomerServiceLog("holidayEvent", "holiday_controller.lifedayServerStart Life Day event handler called.");
        String lifedayString = getCurrentUniverseWideEvents();
        int lifeday = ("," + lifedayString + ",").indexOf(",lifeday,");
        String lifedayRunning = getConfigSetting("GameServer", "lifeday");
        CustomerServiceLog("holidayEvent", "holiday_controller.lifedayServerStart lifedayString: " + lifedayString + " lifeday: " + lifeday + " lifedayRunning: " + lifedayRunning);
        if (holiday.getLifeDayYear() == null)
        {
            CustomerServiceLog("holidayEvent", "holiday_controller.lifedayServerStart event is either not running or not in the server configs.");
            if (lifeday > -1)
            {
                stopHolidayUniverseEvent(null, "lifeday");
            }
        }
        else if (lifedayRunning.equals("true") || lifedayRunning.equals("1"))
        {
            if (lifeday < 0)
            {
                if (!startUniverseWideEvent("lifeday"))
                {
                    CustomerServiceLog("holidayEvent", "holiday_controller.lifedayServerStart startUniverseWideEvent reports FAILURE to start universe wide event.");
                }
                else 
                {
                    CustomerServiceLog("holidayEvent", "holiday_controller.lifedayServerStart startUniverseWideEvent reports SUCCESS starting universe wide event.");
                }
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int lovedayServerStart(obj_id self, dictionary params) throws InterruptedException
    {
        CustomerServiceLog("holidayEvent", "holiday_controller.lovedayServerStart Love Day event handler called.");
        String lovedayString = getCurrentUniverseWideEvents();
        int loveday = ("," + lovedayString + ",").indexOf(",loveday,");
        String lovedayRunning = getConfigSetting("GameServer", "loveday");
        CustomerServiceLog("holidayEvent", "holiday_controller.lovedayServerStart lovedayString: " + lovedayString + " loveday: " + loveday + " lovedayRunning: " + lovedayRunning);
        if (holiday.getLoveDayYear() == null)
        {
            CustomerServiceLog("holidayEvent", "holiday_controller.lovedayServerStart event is either not running or not in the server configs.");
            if (loveday > -1)
            {
                stopHolidayUniverseEvent(null, "loveday");
            }
        }
        else if (lovedayRunning.equals("true") || lovedayRunning.equals("1"))
        {
            if (loveday < 0)
            {
                if (!startUniverseWideEvent("loveday"))
                {
                    CustomerServiceLog("holidayEvent", "holiday_controller.lovedayServerStart startUniverseWideEvent reports FAILURE to start universe wide event.");
                }
                else 
                {
                    CustomerServiceLog("holidayEvent", "holiday_controller.lovedayServerStart startUniverseWideEvent reports SUCCESS starting universe wide event.");
                }
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int empiredayServerStart(obj_id self, dictionary params) throws InterruptedException
    {
        CustomerServiceLog("holidayEvent", "holiday_controller.empiredayServerStart Empire Day event handler called.");
        String empiredayString = getCurrentUniverseWideEvents();
        int empireday = ("," + empiredayString + ",").indexOf(",empireday_ceremony,");
        String empiredayRunning = getConfigSetting("GameServer", "empireday_ceremony");
        CustomerServiceLog("holidayEvent", "holiday_controller.empiredayServerStart empiredayString: " + empiredayString + " empireday: " + empireday + " empiredayRunning: " + empiredayRunning);
        if (holiday.getEmpireDayYear() == null)
        {
            CustomerServiceLog("holidayEvent", "holiday_controller.empiredayServerStart event is either not running or not in the server configs.");
            if (empireday > -1)
            {
                stopHolidayUniverseEvent(null, "empireday_ceremony");
            }
        }
        else if (empiredayRunning.equals("true") || empiredayRunning.equals("1"))
        {
            CustomerServiceLog("holidayEvent", "holiday_controller.empiredayServerStart event is starting.");
            if (empireday < 0)
            {
                if (!startUniverseWideEvent("empireday_ceremony"))
                {
                    CustomerServiceLog("holidayEvent", "holiday_controller.empiredayServerStart startUniverseWideEvent reports FAILURE to start universe wide event.");
                }
                else 
                {
                    CustomerServiceLog("holidayEvent", "holiday_controller.empiredayServerStart startUniverseWideEvent reports SUCCESS starting universe wide event.");
                }
            }
        }
        return SCRIPT_CONTINUE;
    }
    // The planet's event list is transient. A resumed stage can outlive it and a
    // forwarded start can lag the controller. Reconcile without restarting a replay.
    public int syncEndgameLayout(obj_id self, dictionary params) throws InterruptedException
    {
        if (utils.hasScriptVar(self, ENDGAME_START_PENDING))
        {
            if (holiday.getEndgameStage() != holiday.ENDGAME_STAGE_RESTART || holiday.isUniverseEventRunning(holiday.ENDGAME_EVENT))
            {
                utils.removeScriptVar(self, ENDGAME_START_PENDING);
            }
            else
            {
                startUniverseWideEvent(holiday.ENDGAME_EVENT);
            }
        }
        // The universe event can reach the planet after the score is frozen.
        // Notify the roster once when both are ready, including after recovery.
        String replay = holiday.getEndgameFireworkReplay();
        if (replay != null && !replay.equals(utils.getStringScriptVar(self, "endgameFireworkReplay")))
        {
            dictionary gift = new dictionary();
            gift.put("replay", replay);
            messageTo(holiday.getEndgameStateObject(), "sendEndgameFireworks", gift, 0.0f, false);
            utils.setScriptVar(self, "endgameFireworkReplay", replay);
        }
        boolean settled = holiday.syncEndgameRestartLayout();
        if ((!settled || holiday.isEndgameEnabled()) && !hasMessageTo(self, "syncEndgameLayout"))
        {
            messageTo(self, "syncEndgameLayout", null, 5.0f, false);
        }
        return SCRIPT_CONTINUE;
    }
    public int endgameServerStart(obj_id self, dictionary params) throws InterruptedException
    {
        if (params != null && params.getInt(ENDGAME_START_GENERATION) != utils.getIntScriptVar(self, ENDGAME_START_GENERATION))
        {
            return SCRIPT_CONTINUE;
        }
        String endgameString = getCurrentUniverseWideEvents();
        boolean running = holiday.isUniverseEventRunning(holiday.ENDGAME_EVENT);
        CustomerServiceLog("holidayEvent", "holiday_controller.endgameServerStart endgameString: " + endgameString + " endgameRunning: " + getConfigSetting("GameServer", "endgame"));
        if (!holiday.isEndgameEnabled())
        {
            // Absent or false: endgame content stays inactive, and a previously started replay is stopped.
            stopEndgameEvent(self, null);
        }
        else
        {
            if (!running)
            {
                if (!startUniverseWideEvent(holiday.ENDGAME_EVENT))
                {
                    CustomerServiceLog("holidayEvent", "holiday_controller.endgameServerStart startUniverseWideEvent reports FAILURE to start universe wide event.");
                }
                else
                {
                    CustomerServiceLog("holidayEvent", "holiday_controller.endgameServerStart startUniverseWideEvent reports SUCCESS starting universe wide event.");
                }
            }
            beginEndgameReplay(self);
            return SCRIPT_CONTINUE;
        }
        return syncEndgameLayout(self, null);
    }
}
