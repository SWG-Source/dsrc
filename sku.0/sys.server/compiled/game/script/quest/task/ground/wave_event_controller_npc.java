package script.quest.task.ground;

import script.*;
import script.library.*;

import java.util.Vector;

public class wave_event_controller_npc extends script.base_script
{
    public wave_event_controller_npc()
    {
    }
    public static final String dataTableWaveEventPrimaryTargetPre = "PRIMARY_TARGET_WAVE_";
    public static final String dataTableWaveEventGuardPre = "GUARDS_SPAWNED_WAVE_";
    public static final String dataTableWaveEventNumGuardsPre = "NUM_GUARDS_WAVE_";
    public static final String dataTableWaveEventDelayPre = "DELAY_WAVE_";
    public static final String dataTableWaveEventRadiusPre = "RADIUS_WAVE_";
    public static final String dataTableWaveEventUtterancePre = "UTTERANCE_WAVE_";
    public static final String dataTableWaveEventStartMessage = "START_MESSAGE";
    public static final String TASK_TYPE = "wave_event";
    public static final String WAVE_SCRIPT_VAR = "waveEventCurrentWave";
    public static final String PLAYER_SCRIPT_VAR = "waveEventPlayer";
    public static final String PLAYER_LEVEL_SCRIPT_VAR = "waveEventPlayerLevel";
    public static final String CHILDRENLIST_SCRIPT_VAR = "waveEventChildrenList";
    public static final String TEST_MODE_SCRIPT_VAR = "waveEventTestMode";
    public static final String TEST_QUEST_CRC_SCRIPT_VAR = "waveEventTestQuestCrc";
    public static final String TEST_TASK_ID_SCRIPT_VAR = "waveEventTestTaskId";
    public static final boolean LOGGING = false;
    public int waveEventControllerNPCStart(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params.getObjId("player");
        int playerLevel = 0;
        if (params.containsKey("playerLevel"))
        {
            playerLevel = params.getInt("playerLevel");
        }
        if (isIdValid(player))
        {
            if (utils.hasScriptVar(self, WAVE_SCRIPT_VAR))
            {
                int wave = utils.getIntScriptVar(self, WAVE_SCRIPT_VAR);
                if (wave > 0)
                {
                    string_id message = new string_id("quest/groundquests", "wave_event_already_underway_npc");
                    prose_package pp = prose.getPackage(message, player, player);
                    prose.setTO(pp, utils.unpackString(getName(self)));
                    sendSystemMessageProse(player, pp);
                    return SCRIPT_CONTINUE;
                }
            }
            waveEventBegin(self, player, playerLevel);
        }
        return SCRIPT_CONTINUE;
    }
    public int waveEventControllerNPCStartTest(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || params.isEmpty())
        {
            return SCRIPT_CONTINUE;
        }
        obj_id player = params.getObjId("player");
        int questCrc = params.getInt("questCrc");
        int taskId = params.getInt("taskId");
        if (!isIdValid(player) || !exists(player) || !isPlayer(player) || !isGod(player) || getGodLevel(player) < 50)
        {
            return SCRIPT_CONTINUE;
        }
        obj_id playerGroup = getGroupObject(player);
        if (!isIdValid(playerGroup))
        {
            sendSystemMessageTestingOnly(player, "WOD boss tests require a group so the production encounter ownership rules remain active.");
            CustomerServiceLog("wodFrog", "Boss test rejected: player=" + player + " reason=no_group controller=" + self);
            return SCRIPT_CONTINUE;
        }
        if (taskId < 0)
        {
            sendSystemMessageTestingOnly(player, "The WOD boss test supplied invalid encounter data.");
            CustomerServiceLog("wodFrog", "Boss test rejected: player=" + player + " reason=invalid_encounter_data controller=" + self + " questCrc=" + questCrc + " taskId=" + taskId);
            return SCRIPT_CONTINUE;
        }
        String expectedTemplate = groundquests.getTaskStringDataEntry(questCrc, taskId, "SERVER_TEMPLATE");
        if (expectedTemplate == null || expectedTemplate.length() == 0 || !expectedTemplate.equals(getTemplateName(self)))
        {
            sendSystemMessageTestingOnly(player, "The WOD boss test controller does not match the requested production encounter.");
            CustomerServiceLog("wodFrog", "Boss test rejected: player=" + player + " reason=controller_template_mismatch controller=" + self + " expected=" + expectedTemplate + " actual=" + getTemplateName(self));
            return SCRIPT_CONTINUE;
        }
        if (utils.hasScriptVar(self, WAVE_SCRIPT_VAR) && utils.getIntScriptVar(self, WAVE_SCRIPT_VAR) > 0)
        {
            obj_id owner = utils.getObjIdScriptVar(self, PLAYER_SCRIPT_VAR);
            sendSystemMessageTestingOnly(player, "This boss encounter is already underway for " + owner + ".");
            CustomerServiceLog("wodFrog", "Boss test rejected: player=" + player + " reason=encounter_busy controller=" + self + " owner=" + owner);
            return SCRIPT_CONTINUE;
        }
        utils.setScriptVar(self, TEST_MODE_SCRIPT_VAR, true);
        utils.setScriptVar(self, TEST_QUEST_CRC_SCRIPT_VAR, questCrc);
        utils.setScriptVar(self, TEST_TASK_ID_SCRIPT_VAR, taskId);
        CustomerServiceLog("wodFrog", "Boss test starting: player=" + player + " controller=" + self + " questCrc=" + questCrc + " taskId=" + taskId);
        waveEventBegin(self, player, 0);
        if (!utils.hasScriptVar(self, WAVE_SCRIPT_VAR) || utils.getIntScriptVar(self, WAVE_SCRIPT_VAR) <= 0)
        {
            sendSystemMessageTestingOnly(player, "The WOD boss test failed to start. No quest state was changed.");
            CustomerServiceLog("wodFrog", "Boss test failed to start: player=" + player + " controller=" + self + " questCrc=" + questCrc + " taskId=" + taskId);
            clearEventArea(self);
        }
        return SCRIPT_CONTINUE;
    }
    public int waveEventControllerNPCTestReset(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || params.isEmpty())
        {
            return SCRIPT_CONTINUE;
        }
        obj_id player = params.getObjId("player");
        obj_id owner = utils.getObjIdScriptVar(self, PLAYER_SCRIPT_VAR);
        if (!isIdValid(player) || !exists(player) || !isGod(player) || getGodLevel(player) < 50)
        {
            return SCRIPT_CONTINUE;
        }
        if (!utils.hasScriptVar(self, TEST_MODE_SCRIPT_VAR) || !isIdValid(owner) || !owner.equals(player))
        {
            sendSystemMessageTestingOnly(player, "You do not own an active WOD boss test on this controller.");
            CustomerServiceLog("wodFrog", "Boss test reset rejected: player=" + player + " controller=" + self + " owner=" + owner);
            return SCRIPT_CONTINUE;
        }
        CustomerServiceLog("wodFrog", "Boss test reset: player=" + player + " controller=" + self);
        sendSystemMessageTestingOnly(player, "Resetting your WOD boss test encounter.");
        clearEventArea(self);
        return SCRIPT_CONTINUE;
    }
    public void waveEventBegin(obj_id self, obj_id player, int playerLevel) throws InterruptedException
    {
        int wave = 1;
        float delay = waveEventGetWaveDelay(self, player, wave);
        if (delay > -1)
        {
            boolean testMode = utils.hasScriptVar(self, TEST_MODE_SCRIPT_VAR);
            int testQuestCrc = testMode ? utils.getIntScriptVar(self, TEST_QUEST_CRC_SCRIPT_VAR) : -1;
            int testTaskId = testMode ? utils.getIntScriptVar(self, TEST_TASK_ID_SCRIPT_VAR) : -1;
            clearEventArea(self);
            if (testMode)
            {
                utils.setScriptVar(self, TEST_MODE_SCRIPT_VAR, true);
                utils.setScriptVar(self, TEST_QUEST_CRC_SCRIPT_VAR, testQuestCrc);
                utils.setScriptVar(self, TEST_TASK_ID_SCRIPT_VAR, testTaskId);
            }
            dictionary webster = trial.getSessionDict(self);
            messageTo(self, "defaultEventReset", webster, 600, false);
            utils.setScriptVar(self, WAVE_SCRIPT_VAR, wave);
            utils.setScriptVar(self, PLAYER_SCRIPT_VAR, player);
            utils.setScriptVar(self, PLAYER_LEVEL_SCRIPT_VAR, playerLevel);
            prose_package pp = new prose_package();
            pp.stringId = new string_id("quest/groundquests", "wave_event_starting");
            dictionary questData = getwaveEventQuestData(self, player);
            if (questData != null && !questData.isEmpty())
            {
                boolean taskFound = questData.getBoolean("waveEventTaskFound");
                if (taskFound)
                {
                    int questCrc = questData.getInt("waveEventQuestCrc");
                    int taskId = questData.getInt("waveEventTaskId");
                    String newMsg = groundquests.getTaskStringDataEntry(questCrc, taskId, dataTableWaveEventStartMessage);
                    if (newMsg != null && !newMsg.equals(""))
                    {
                        pp.stringId = utils.unpackString(newMsg);
                    }
                }
            }
            sendSystemMessageProse(player, pp);
            messageTo(self, "waveEventSpawnNextWave", webster, delay, false);
            if (hasObjVar(self, "questFlavorObject"))
            {
                messageTo(self, "handleQuestFlavorObject", null, 0, false);
            }
        }
        return;
    }
    public dictionary getwaveEventQuestData(obj_id self, obj_id player) throws InterruptedException
    {
        dictionary webster = new dictionary();
        if (utils.hasScriptVar(self, TEST_MODE_SCRIPT_VAR))
        {
            webster.put("waveEventTaskFound", true);
            webster.put("waveEventQuestCrc", utils.getIntScriptVar(self, TEST_QUEST_CRC_SCRIPT_VAR));
            webster.put("waveEventTaskId", utils.getIntScriptVar(self, TEST_TASK_ID_SCRIPT_VAR));
            return webster;
        }
        int questCrc = -1;
        int taskId = -1;
        boolean taskFound = false;
        String itemTemplateName = getTemplateName(self);
        dictionary tasks = groundquests.getActiveTasksForTaskType(player, TASK_TYPE);
        if ((tasks != null) && !tasks.isEmpty())
        {
            java.util.Enumeration keys = tasks.keys();
            while (keys.hasMoreElements())
            {
                String questCrcString = (String)keys.nextElement();
                int tempQuestCrc = utils.stringToInt(questCrcString);
                int[] tasksForCurrentQuest = tasks.getIntArray(questCrcString);
                for (int tempTaskId : tasksForCurrentQuest) {
                    String baseObjVar = groundquests.getBaseObjVar(player, TASK_TYPE, questGetQuestName(tempQuestCrc), tempTaskId);
                    String retrieveTemplateName = groundquests.getTaskStringDataEntry(tempQuestCrc, tempTaskId, "SERVER_TEMPLATE");
                    if (retrieveTemplateName != null && itemTemplateName.equals(retrieveTemplateName)) {
                        questCrc = tempQuestCrc;
                        taskId = tempTaskId;
                        taskFound = true;
                    }
                }
            }
        }
        webster.put("waveEventTaskFound", taskFound);
        webster.put("waveEventQuestCrc", questCrc);
        webster.put("waveEventTaskId", taskId);
        return webster;
    }
    public float waveEventGetWaveDelay(obj_id self, obj_id player, int wave) throws InterruptedException
    {
        int delay = -1;
        dictionary webster = getwaveEventQuestData(self, player);
        if (webster != null && !webster.isEmpty())
        {
            boolean taskFound = webster.getBoolean("waveEventTaskFound");
            if (taskFound)
            {
                int questCrc = webster.getInt("waveEventQuestCrc");
                int taskId = webster.getInt("waveEventTaskId");
                String dataTableWaveEventDelay = dataTableWaveEventDelayPre + wave;
                delay = groundquests.getTaskIntDataEntry(questCrc, taskId, dataTableWaveEventDelay);
            }
        }
        return delay;
    }
    public int waveEventSpawnNextWave(obj_id self, dictionary params) throws InterruptedException
    {
        if (!trial.verifySession(self, params))
        {
            return SCRIPT_CONTINUE;
        }
        int wave = utils.getIntScriptVar(self, WAVE_SCRIPT_VAR);
        obj_id player = utils.getObjIdScriptVar(self, PLAYER_SCRIPT_VAR);
        int playerLevel = utils.getIntScriptVar(self, PLAYER_LEVEL_SCRIPT_VAR);
        if (!isValidId(player))
        {
            messageTo(self, "cleanupEvent", null, 2, false);
            return SCRIPT_CONTINUE;
        }
        dictionary webster = getwaveEventQuestData(self, player);
        if (webster != null && !webster.isEmpty())
        {
            boolean taskFound = webster.getBoolean("waveEventTaskFound");
            if (taskFound)
            {
                int questCrc = webster.getInt("waveEventQuestCrc");
                int taskId = webster.getInt("waveEventTaskId");
                String dataTableWaveEventPrimaryTarget = dataTableWaveEventPrimaryTargetPre + wave;
                String waveEventPrimaryTarget = groundquests.getTaskStringDataEntry(questCrc, taskId, dataTableWaveEventPrimaryTarget);
                if (waveEventPrimaryTarget != null && waveEventPrimaryTarget.length() > 0)
                {
                    String dataTableWaveEventRadius = dataTableWaveEventRadiusPre + wave;
                    float radius = groundquests.getTaskFloatDataEntry(questCrc, taskId, dataTableWaveEventRadius);
                    location spawnLoc = spawning.getRandomLocationAtDistance(getLocation(self), radius);
                    obj_id spawnedPrimaryTarget = obj_id.NULL_ID;
                    if (playerLevel > 0)
                    {
                        spawnedPrimaryTarget = create.object(waveEventPrimaryTarget, spawnLoc, playerLevel);
                    }
                    else 
                    {
                        spawnedPrimaryTarget = create.object(waveEventPrimaryTarget, spawnLoc);
                    }
                    if (!isIdValid(spawnedPrimaryTarget))
                    {
                        messageTo(self, "cleanupEvent", null, 2, false);
                        return SCRIPT_CONTINUE;
                    }
                    setHibernationDelay(spawnedPrimaryTarget, 3600.0f);
                    trial.setParent(self, spawnedPrimaryTarget, true);
                    trial.setInterest(spawnedPrimaryTarget);
                    utils.setScriptVar(spawnedPrimaryTarget, "waveEventPlayer", player);
                    String dataTableWaveEventUtterance = dataTableWaveEventUtterancePre + wave;
                    String utterance = groundquests.getTaskStringDataEntry(questCrc, taskId, dataTableWaveEventUtterance);
                    if (utterance != null && utterance.length() > 0)
                    {
                        utils.setScriptVar(spawnedPrimaryTarget, "waveEventUtterance", utterance);
                    }
                    attachScript(spawnedPrimaryTarget, "quest.task.ground.wave_event_on_creature");
                    Vector waveEventChildrenList = new Vector();
                    waveEventChildrenList.setSize(0);
                    utils.addElement(waveEventChildrenList, spawnedPrimaryTarget);
                    utils.setScriptVar(self, CHILDRENLIST_SCRIPT_VAR, waveEventChildrenList);
                    String dataTableWaveEventGuard = dataTableWaveEventGuardPre + wave;
                    String waveEventGuard = groundquests.getTaskStringDataEntry(questCrc, taskId, dataTableWaveEventGuard);
                    if (waveEventGuard != null && waveEventGuard.length() > 0)
                    {
                        String dataTableWaveEventNumGuards = dataTableWaveEventNumGuardsPre + wave;
                        int waveEventNumGuards = groundquests.getTaskIntDataEntry(questCrc, taskId, dataTableWaveEventNumGuards);
                        if (waveEventNumGuards > 0)
                        {
                            for (int i = 0; i < waveEventNumGuards; i++)
                            {
                                location guardLoc = spawning.getRandomLocationAtDistance(getLocation(self), radius);
                                obj_id spawnedGuard = obj_id.NULL_ID;
                                if (playerLevel > 0)
                                {
                                    spawnedGuard = create.object(waveEventGuard, spawnLoc, playerLevel);
                                }
                                else 
                                {
                                    spawnedGuard = create.object(waveEventGuard, spawnLoc);
                                }
                                if (!isIdValid(spawnedGuard))
                                {
                                    if (otherClanBossQuest(questCrc) != groundquests.INVALID_QUEST)
                                    {
                                        clearEventArea(self);
                                    }
                                    return SCRIPT_CONTINUE;
                                }
                                setHibernationDelay(spawnedGuard, 3600.0f);
                                trial.setParent(self, spawnedGuard, true);
                                trial.setInterest(spawnedGuard);
                                attachScript(spawnedGuard, "quest.task.ground.wave_event_on_creature");
                                if (!utils.hasScriptVar(self, CHILDRENLIST_SCRIPT_VAR))
                                {
                                    messageTo(self, "cleanupEvent", null, 2, false);
                                    return SCRIPT_CONTINUE;
                                }
                                waveEventChildrenList = utils.getResizeableObjIdArrayScriptVar(self, CHILDRENLIST_SCRIPT_VAR);
                                if (waveEventChildrenList != null)
                                {
                                    utils.addElement(waveEventChildrenList, spawnedGuard);
                                    if (waveEventChildrenList != null && waveEventChildrenList.size() > 0)
                                    {
                                        utils.setScriptVar(self, CHILDRENLIST_SCRIPT_VAR, waveEventChildrenList);
                                    }
                                }
                                else 
                                {
                                    messageTo(self, "cleanupEvent", null, 2, false);
                                    return SCRIPT_CONTINUE;
                                }
                            }
                        }
                    }
                }
                else 
                {
                    groundquests.questOutputDebugInfo(self, TASK_TYPE, "waveEventSpawnNextWave", "No more waves to spawn...the wave event has ended.");
                    messageTo(self, "cleanupEvent", params, 2, false);
                }
            }
            else 
            {
                groundquests.questOutputDebugInfo(self, TASK_TYPE, "waveEventSpawnNextWave", "No active wave event task was found for this player(" + player + ") and this object(" + getTemplateName(self) + ").");
                messageTo(self, "cleanupEvent", null, 2, false);
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int waveEventChildDestroyed(obj_id self, dictionary params) throws InterruptedException
    {
        if (params != null && !params.isEmpty())
        {
            obj_id player = utils.getObjIdScriptVar(self, PLAYER_SCRIPT_VAR);
            if (isIdValid(player))
            {
                obj_id child = params.getObjId("waveEventChild");
                if (utils.hasScriptVar(self, CHILDRENLIST_SCRIPT_VAR))
                {
                    Vector waveEventChildrenList = utils.getResizeableObjIdArrayScriptVar(self, CHILDRENLIST_SCRIPT_VAR);
                    
                    if (waveEventChildrenList != null)
                    {
                        if (waveEventChildrenList.contains(child))
                        {
                            waveEventChildrenList.removeElement(child);
                        }
                        if (waveEventChildrenList.size() > 0)
                        {
                            utils.setScriptVar(self, CHILDRENLIST_SCRIPT_VAR, waveEventChildrenList);
                            return SCRIPT_CONTINUE;
                        }
                        else 
                        {
                            utils.removeScriptVar(self, CHILDRENLIST_SCRIPT_VAR);
                            int previousWave = utils.getIntScriptVar(self, WAVE_SCRIPT_VAR);
                            int nextWave = previousWave + 1;
                            float delay = waveEventGetWaveDelay(self, player, nextWave);
                            if (delay > -1)
                            {
                                dictionary webster = trial.getSessionDict(self);
                                utils.setScriptVar(self, WAVE_SCRIPT_VAR, nextWave);
                                messageTo(self, "waveEventSpawnNextWave", webster, delay, false);
                                return SCRIPT_CONTINUE;
                            }
                            messageTo(self, "cleanupEvent", trial.getSessionDict(self), 2, false);
                            return SCRIPT_CONTINUE;
                        }
                    }
                }
            }
        }
        messageTo(self, "cleanupEvent", null, 2, false);
        return SCRIPT_CONTINUE;
    }
    public void spoutChildrenListScriptVar(obj_id self, obj_id player) throws InterruptedException
    {
        if (isGod(player))
        {
            sendSystemMessage(player, "Spouting waveEventChildrenList scriptvar value...", "");
            Vector testList = utils.getResizeableObjIdArrayScriptVar(self, CHILDRENLIST_SCRIPT_VAR);
            if (testList != null)
            {
                for (int j = 0; j < testList.size(); j++)
                {
                    sendSystemMessage(player, "testList[" + j + "] = " + ((obj_id)testList.get(j)), "");
                }
            }
        }
    }
    public int defaultEventReset(obj_id self, dictionary params) throws InterruptedException
    {
        if (!trial.verifySession(self, params))
        {
            return SCRIPT_CONTINUE;
        }
        if (utils.hasScriptVar(self, TEST_MODE_SCRIPT_VAR))
        {
            CustomerServiceLog("wodFrog", "Boss test timed out: controller=" + self + " owner=" + utils.getObjIdScriptVar(self, PLAYER_SCRIPT_VAR));
        }
        clearEventArea(self);
        return SCRIPT_CONTINUE;
    }
    private int otherClanBossQuest(int questCrc) throws InterruptedException
    {
        switch (questGetQuestName(questCrc))
        {
            case "quest/wod_kyrisa_boss_fight":
                return questGetQuestId("quest/wod_kyrisa_boss_fight_ns");
            case "quest/wod_kyrisa_boss_fight_ns":
                return questGetQuestId("quest/wod_kyrisa_boss_fight");
            case "quest/wod_queen_mother_boss_fight":
                return questGetQuestId("quest/wod_queen_mother_boss_fight_ns");
            case "quest/wod_queen_mother_boss_fight_ns":
                return questGetQuestId("quest/wod_queen_mother_boss_fight");
            default:
                return groundquests.INVALID_QUEST;
        }
    }
    private void completeClanBossTasks(obj_id self, obj_id player, int questCrc, int taskId, int otherQuest) throws InterruptedException
    {
        questCompleteTask(questCrc, taskId, player);
        obj_id[] members = groundquests.getGroupMembersInRange(self, player);
        if (members == null)
        {
            return;
        }
        String taskName = groundquests.getTaskStringDataEntry(questCrc, taskId, "TASK_NAME");
        int otherTask = groundquests.getTaskId(otherQuest, taskName);
        for (obj_id member : members)
        {
            if (player.equals(member))
            {
                continue;
            }
            if (questIsTaskActive(questCrc, taskId, member))
            {
                questCompleteTask(questCrc, taskId, member);
            }
            else if (otherTask >= 0 && questIsTaskActive(otherQuest, otherTask, member))
            {
                questCompleteTask(otherQuest, otherTask, member);
            }
        }
    }
    public int cleanupEvent(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = utils.getObjIdScriptVar(self, PLAYER_SCRIPT_VAR);
        if (!isValidId(player))
        {
            clearEventArea(self);
            return SCRIPT_CONTINUE;
        }
        if (utils.hasScriptVar(self, TEST_MODE_SCRIPT_VAR))
        {
            CustomerServiceLog("wodFrog", "Boss test completed without quest mutation: player=" + player + " controller=" + self);
            clearEventArea(self);
            return SCRIPT_CONTINUE;
        }
        dictionary webster = getwaveEventQuestData(self, player);
        if (webster != null && !webster.isEmpty())
        {
            boolean taskFound = webster.getBoolean("waveEventTaskFound");
            if (taskFound)
            {
                int questCrc = webster.getInt("waveEventQuestCrc");
                int taskId = webster.getInt("waveEventTaskId");
                int otherQuest = otherClanBossQuest(questCrc);
                if (otherQuest != groundquests.INVALID_QUEST)
                {
                    // Only exhaustion of the waves carries the session. Failed spawns also request cleanup.
                    boolean wavesCleared = params != null && params.containsKey(trial.MESSAGE_SESSION);
                    if (wavesCleared && !trial.verifySession(self, params))
                    {
                        return SCRIPT_CONTINUE;
                    }
                    if (!wavesCleared || !exists(player) || !player.isLoaded() || !questIsTaskActive(questCrc, taskId, player))
                    {
                        clearEventArea(self);
                        return SCRIPT_CONTINUE;
                    }
                    completeClanBossTasks(self, player, questCrc, taskId, otherQuest);
                }
                else
                {
                    questCompleteTask(questCrc, taskId, player);
                    groundquests.completeTaskForGroupMembersInRange(self, player, questCrc, taskId);
                }
                clearEventArea(self, player, true);
                return SCRIPT_CONTINUE;
            }
        }
        clearEventArea(self);
        return SCRIPT_CONTINUE;
    }
    public int waveEventControllerNPCForceReset(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params.getObjId("player");
        if (isIdValid(player))
        {
            sendSystemMessage(player, "Reseting wave event controller...", "");
        }
        clearEventArea(self);
        return SCRIPT_CONTINUE;
    }
    public void clearEventArea(obj_id self) throws InterruptedException
    {
        clearEventArea(self, obj_id.NULL_ID, false);
    }
    public void clearEventArea(obj_id self, obj_id player, boolean taskCompleted) throws InterruptedException
    {
        utils.setScriptVar(self, WAVE_SCRIPT_VAR, 0);
        utils.removeScriptVar(self, PLAYER_SCRIPT_VAR);
        utils.removeScriptVar(self, PLAYER_LEVEL_SCRIPT_VAR);
        utils.removeScriptVar(self, CHILDRENLIST_SCRIPT_VAR);
        utils.removeScriptVar(self, TEST_MODE_SCRIPT_VAR);
        utils.removeScriptVar(self, TEST_QUEST_CRC_SCRIPT_VAR);
        utils.removeScriptVar(self, TEST_TASK_ID_SCRIPT_VAR);
        trial.bumpSession(self);
        obj_id[] objects = trial.getChildrenInRange(self, self, 1000.0f);
        if (objects == null || objects.length == 0)
        {
            return;
        }
        for (obj_id child : objects) {
            if (isIdValid(child) && child != self && !isPlayer(child)) {
                if (!hasScript(child, "corpse.ai_corpse")) {
                    trial.cleanupObject(child);
                }
            }
        }
        if (hasObjVar(self, "questFlavorObject"))
        {
            dictionary webster = new dictionary();
            webster.put("taskCompleted", taskCompleted);
            webster.put("player", player);
            messageTo(self, "handleQuestFlavorObjectCleanup", webster, 0, false);
        }
    }
    public void doLogging(String section, String message) throws InterruptedException
    {
        if (LOGGING)
        {
            LOG("doLogging/wave_spawner/" + section, message);
        }
    }
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menuInfo) throws InterruptedException
    {
        if (isGod(player))
        {
            int menu = menuInfo.addRootMenu(menu_info_types.SERVER_MENU1, new string_id("ui_radial", "wave_event_reset"));
            menu_info_data menuInfoData = menuInfo.getMenuItemById(menu);
            if (menuInfoData != null)
            {
                menuInfoData.setServerNotify(true);
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item == menu_info_types.SERVER_MENU1)
        {
            if (isGod(player))
            {
                sendSystemMessage(player, "Reseting wave event controller...", "");
                clearEventArea(self);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
}
