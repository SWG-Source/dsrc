package script.conversation;

import script.library.*;
import script.*;

public class imperial_empire_day_kaythree extends script.base_script
{
    public imperial_empire_day_kaythree()
    {
    }
    public static String c_stringFile = "conversation/imperial_empire_day_kaythree";
    public boolean imperial_empire_day_kaythree_condition__defaultCondition(obj_id player, obj_id npc) throws InterruptedException
    {
        return true;
    }
    public boolean imperial_empire_day_kaythree_condition_isEntertainerOrTrader(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (imperial_empire_day_kaythree_condition_isEntertainer(player, npc) || imperial_empire_day_kaythree_condition_isTrader(player, npc));
    }
    public boolean imperial_empire_day_kaythree_condition_hasNotCraftedSupplies(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        for (int i = 0; i < holiday.ALL_IMPERIAL_QUESTS.length; i++)
        {
            if (groundquests.isQuestActive(player, holiday.ALL_IMPERIAL_QUESTS[i]) && groundquests.isTaskActive(player, holiday.ALL_IMPERIAL_QUESTS[i], "crafteSupplies"))
            {
                return true;
            }
        }
        return false;
    }
    public boolean imperial_empire_day_kaythree_condition_isEntertainerOrTraderAndNeverMetNotChampion(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (imperial_empire_day_kaythree_condition_isEntertainerOrTrader(player, npc) && !imperial_empire_day_kaythree_condition_alreadyKnowsKaythree(player, npc) && !imperial_empire_day_kaythree_condition_isChampion(player, npc));
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompletedEntertainerOneNotTwo(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_01) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_02));
    }
    public boolean imperial_empire_day_kaythree_condition_hasAMissionActive(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        for (int i = 0; i < holiday.ALL_IMPERIAL_QUESTS.length; i++)
        {
            if (groundquests.isQuestActive(player, holiday.ALL_IMPERIAL_QUESTS[i]))
            {
                return true;
            }
        }
        return false;
    }
    public boolean imperial_empire_day_kaythree_condition_alreadyKnowsKaythree(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (imperial_empire_day_kaythree_condition_isEntertainer(player, npc) && groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_01)) || (imperial_empire_day_kaythree_condition_isTrader(player, npc) && (groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_DOMESTICS) || groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_ENG) || groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_MUNITIONS) || groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_STRUC)));
    }
    public boolean imperial_empire_day_kaythree_condition_hasRecoveryCollectionPrerequisite(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return hasCompletedCollectionSlotPrereq(player, holiday.IMPERIAL_ANTIPROP_COUNTER_SLOT);
    }
    public boolean imperial_empire_day_kaythree_condition_isChampion(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return hasCompletedCollectionSlot(player, holiday.EMPIRE_DAY_CHAMPION_BADGE);
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompletedEntertainerTwoNotThree(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_02) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_03));
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompletedEntertainerThreeNotFour(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_03) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_04));
    }
    public boolean imperial_empire_day_kaythree_condition_isRebelPlayer(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (factions.isRebel(player));
    }
    public boolean imperial_empire_day_kaythree_condition_isNeutralPlayer(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (!factions.isImperial(player) && !factions.isRebel(player));
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompletedEntertainerFourNotFive(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_04) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_05));
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompletedEntertainerFiveNotSix(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_05) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_06));
    }
    public boolean imperial_empire_day_kaythree_condition_isEntertainerWaitingForSignal(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (imperial_empire_day_kaythree_condition_isEntertainer(player, npc) && imperial_empire_day_kaythree_condition_alreadyKnowsKaythree(player, npc) && imperial_empire_day_kaythree_condition_hasEntertainerMissionWithTask(player, npc));
    }
    public boolean imperial_empire_day_kaythree_condition_hasEntertainerMissionWithTask(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        for (int i = 0; i < holiday.ALL_IMPERIAL_ENTERTAINER_QUESTS.length; i++)
        {
            if (groundquests.isQuestActive(player, holiday.ALL_IMPERIAL_ENTERTAINER_QUESTS[i]) && groundquests.isTaskActive(player, holiday.ALL_IMPERIAL_ENTERTAINER_QUESTS[i], "waitingForCredit"))
            {
                return true;
            }
        }
        return false;
    }
    public boolean imperial_empire_day_kaythree_condition_isNeutralWorkingForRebel(obj_id player, obj_id npc) throws InterruptedException
    {
        if (imperial_empire_day_kaythree_condition_isNeutralPlayer(player, npc))
        {
            return (((getCollectionSlotValue(player, holiday.REBEL_ENGINEERING_START_SLOT) > 0) && !hasCompletedCollection(player, holiday.REBEL_ENGINEERING_COLLECTION)) || ((getCollectionSlotValue(player, holiday.REBEL_ENTERTAINER_START_SLOT) > 0) && !hasCompletedCollection(player, holiday.REBEL_ENTERTAINER_COLLECTION)));
        }
        return false;
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompleted1stMissionNot2nd(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_DOMESTICS) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_DOMESTICS)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_ENG) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_ENG)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_MUNITIONS) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_MUNITIONS)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_STRUC) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_STRUC));
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompleted2ndMissionNot3rd(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_DOMESTICS) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_DOMESTICS)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_ENG) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_ENG)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_MUNITIONS) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_MUNITIONS)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_STRUC) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_STRUC));
    }
    public boolean imperial_empire_day_kaythree_condition_isEnterainerOrTraderAndNeverMetKaythreeIsChampion(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (imperial_empire_day_kaythree_condition_isChampion(player, npc) && !imperial_empire_day_kaythree_condition_alreadyKnowsKaythree(player, npc) && imperial_empire_day_kaythree_condition_isEntertainerOrTrader(player, npc));
    }
    public boolean imperial_empire_day_kaythree_condition_isChampionKnowsKaythree(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (imperial_empire_day_kaythree_condition_isChampion(player, npc) && imperial_empire_day_kaythree_condition_alreadyKnowsKaythree(player, npc));
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompleted3rdMissionNot4th(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_DOMESTICS) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_DOMESTICS)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_ENG) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_ENG)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_MUNITIONS) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_MUNITIONS)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_STRUC) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_STRUC));
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompleted4thMissionNot5th(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_DOMESTICS) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_DOMESTICS)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_ENG) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_ENG)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_MUNITIONS) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_MUNITIONS)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_STRUC) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_STRUC));
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompleted5thMissionNot6th(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_DOMESTICS) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_DOMESTICS)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_ENG) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_ENG)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_MUNITIONS) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_MUNITIONS)) || (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_STRUC) && !groundquests.isQuestActiveOrComplete(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_STRUC));
    }
    public boolean imperial_empire_day_kaythree_condition_hasCompleted6thMission(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        if ((imperial_empire_day_kaythree_condition_isEntertainer(player, npc) && groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_06)))
        {
            return true;
        }
        else if (imperial_empire_day_kaythree_condition_isTrader(player, npc) && (groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_DOMESTICS) || groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_ENG) || groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_MUNITIONS) || groundquests.hasCompletedQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_STRUC)))
        {
            return true;
        }
        return false;
    }
    public boolean imperial_empire_day_kaythree_condition_isEntertainer(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return utils.isProfession(player, utils.ENTERTAINER);
    }
    public boolean imperial_empire_day_kaythree_condition_isTrader(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return utils.isProfession(player, utils.TRADER);
    }
    public boolean imperial_empire_day_kaythree_condition_isStructuresTrader(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return hasSkill(player, "class_structures_phase1_novice");
    }
    public boolean imperial_empire_day_kaythree_condition_isEngineeringTrader(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return hasSkill(player, "class_engineering_phase1_novice");
    }
    public boolean imperial_empire_day_kaythree_condition_isMunitionsTrader(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return hasSkill(player, "class_munitions_phase1_novice");
    }
    public boolean imperial_empire_day_kaythree_condition_isDomesticsTrader(obj_id player, obj_id npc) throws InterruptedException
    {
        faceTo(npc, player);
        return hasSkill(player, "class_domestics_phase1_novice");
    }
    public void imperial_empire_day_kaythree_action_grantDomesticsMissionOne(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_DOMESTICS, false);
        if (getCollectionSlotValue(player, holiday.IMPERIAL_ENGINEERING_START_SLOT) <= 0)
        {
            imperial_empire_day_kaythree_action_grantEngineeringCollectionStart(player, npc);
        }
    }
    public void imperial_empire_day_kaythree_action_grantDomesticsMissionTwo(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_DOMESTICS, false);
    }
    public void imperial_empire_day_kaythree_action_grantDomesticsMissionThree(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_DOMESTICS, false);
    }
    public void imperial_empire_day_kaythree_action_grantDomesticsMissionFour(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_DOMESTICS, false);
    }
    public void imperial_empire_day_kaythree_action_grantDomesticsMissionFive(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_DOMESTICS, false);
    }
    public void imperial_empire_day_kaythree_action_spawnTroopers(obj_id player, obj_id npc) throws InterruptedException
    {
        for (int i = 0; i < 3; i++)
        {
            location guardLocation = groundquests.getRandom2DLocationAroundLocation(npc, 1, 1, 5, 12);
            int mobLevel = getLevel(player);
            obj_id guard = create.object("imperial_emperorsday_ceremony_sentry", guardLocation, mobLevel);
            attachScript(guard, "event.emp_day.factional_guard_self_destruct");
            startCombat(guard, player);
        }
    }
    public void imperial_empire_day_kaythree_action_grantDomesticsMissionSix(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_DOMESTICS, false);
    }
    public void imperial_empire_day_kaythree_action_grantEntertainerOne(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_01, false);
        modifyCollectionSlotValue(player, holiday.IMPERIAL_ENTERTAINER_START_SLOT, 1);
    }
    public void imperial_empire_day_kaythree_action_grantEntertainerTwo(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_02, false);
    }
    public void imperial_empire_day_kaythree_action_grantEntertainerThree(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_03, false);
    }
    public void imperial_empire_day_kaythree_action_grantEntertainerFour(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_04, false);
    }
    public void imperial_empire_day_kaythree_action_grantEntertainerFive(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_05, false);
    }
    public void imperial_empire_day_kaythree_action_checkHolidayTimeStampOnPlayer(obj_id player, obj_id npc) throws InterruptedException
    {
    }
    public void imperial_empire_day_kaythree_action_grantEntertainerSix(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_ENTERTAINER_06, false);
    }
    public void imperial_empire_day_kaythree_action_entertainerSendSignalIncrementCollection(obj_id player, obj_id npc) throws InterruptedException
    {
        groundquests.sendSignal(player, "creditReceived");
        if (hasCompletedCollectionSlotPrereq(player, holiday.IMPERIAL_ENTERTAINER_COUNTER_SLOT))
        {
            modifyCollectionSlotValue(player, holiday.IMPERIAL_ENTERTAINER_COUNTER_SLOT, 1);
        }
    }
    public void imperial_empire_day_kaythree_action_grantEngineeringCollectionStart(obj_id player, obj_id npc) throws InterruptedException
    {
        if (getCollectionSlotValue(player, holiday.IMPERIAL_ENGINEERING_START_SLOT) <= 0)
        {
            modifyCollectionSlotValue(player, holiday.IMPERIAL_ENGINEERING_START_SLOT, 1);
        }
    }
    public void imperial_empire_day_kaythree_action_grantEngineeringMissionOne(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_ENG, false);
        if (getCollectionSlotValue(player, holiday.IMPERIAL_ENGINEERING_START_SLOT) <= 0)
        {
            imperial_empire_day_kaythree_action_grantEngineeringCollectionStart(player, npc);
        }
    }
    public void imperial_empire_day_kaythree_action_grantEngineeringMissionTwo(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_ENG, false);
    }
    public void imperial_empire_day_kaythree_action_grantEngineeringMissionThree(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_ENG, false);
    }
    public void imperial_empire_day_kaythree_action_grantEngineeringMissionFour(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_ENG, false);
    }
    public void imperial_empire_day_kaythree_action_grantEngineeringMissionFive(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_ENG, false);
    }
    public void imperial_empire_day_kaythree_action_grantEnigineeringMissionSix(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_ENG, false);
    }
    public void imperial_empire_day_kaythree_action_grantMunitionsMissionOne(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_MUNITIONS, false);
        if (getCollectionSlotValue(player, holiday.IMPERIAL_ENGINEERING_START_SLOT) <= 0)
        {
            imperial_empire_day_kaythree_action_grantEngineeringCollectionStart(player, npc);
        }
    }
    public void imperial_empire_day_kaythree_action_grantMunitionsMissionTwo(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_MUNITIONS, false);
    }
    public void imperial_empire_day_kaythree_action_grantMunitionsMissionThree(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_MUNITIONS, false);
    }
    public void imperial_empire_day_kaythree_action_grantMunitionsMissionFour(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_MUNITIONS, false);
    }
    public void imperial_empire_day_kaythree_action_grantMunitionsMissionFive(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_MUNITIONS, false);
    }
    public void imperial_empire_day_kaythree_action_grantMunitionsMissionSix(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_MUNITIONS, false);
    }
    public void imperial_empire_day_kaythree_action_grantStructuresMissionOne(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_01_STRUC, false);
        if (getCollectionSlotValue(player, holiday.IMPERIAL_ENGINEERING_START_SLOT) <= 0)
        {
            imperial_empire_day_kaythree_action_grantEngineeringCollectionStart(player, npc);
        }
    }
    public void imperial_empire_day_kaythree_action_grantStructuresMissionTwo(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_02_STRUC, false);
    }
    public void imperial_empire_day_kaythree_action_grantStructuresMissionThree(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_03_STRUC, false);
    }
    public void imperial_empire_day_kaythree_action_grantStructuresMissionFour(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_04_STRUC, false);
    }
    public void imperial_empire_day_kaythree_action_grantStructuresMissionFive(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_05_STRUC, false);
    }
    public void imperial_empire_day_kaythree_action_grantStructuresMissionSix(obj_id player, obj_id npc) throws InterruptedException
    {
        holiday.grantEmpireDayQuest(player, holiday.EMPIREDAYQUEST_IMP_CRASHSITE_06_STRUC, false);
    }
    public String imperial_empire_day_kaythree_tokenTO_timeLeftRecruitment(obj_id player, obj_id npc) throws InterruptedException
    {
        String returnString = holiday.getTimeRemainingBeforeLockoutRemoved(player, holiday.EMPIRE_DAY_RECRUITMENT_TIMESTAMP);
        if (returnString == null || returnString.equals(""))
        {
            return "might have to contact Customer Service. I can't seem to get any time data off your character.";
        }
        return returnString;
    }
    public String imperial_empire_day_kaythree_tokenTO_timeLeftPropaganda(obj_id player, obj_id npc) throws InterruptedException
    {
        String returnString = holiday.getTimeRemainingBeforeLockoutRemoved(player, holiday.EMPIRE_DAY_PROPAGANDA_TIMESTAMP);
        if (returnString == null || returnString.equals(""))
        {
            return "might have to contact Customer Service. I can't seem to get any time data off your character.";
        }
        return returnString;
    }
    public int imperial_empire_day_kaythree_tokenDI_notUsed(obj_id player, obj_id npc) throws InterruptedException
    {
        return 0;
    }
    public int imperial_empire_day_kaythree_handleBranch2(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_306"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_307");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch6(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_298"))
        {
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerOneNotTwo(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_148");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_150");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 74);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerTwoNotThree(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_157");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_161");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 76);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerThreeNotFour(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_189");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_253");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 78);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerFourNotFive(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_257");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_259");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 80);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerFiveNotSix(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_263");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_265");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 82);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted6thMission(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_301");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_303");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch7(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_192"))
        {
            if (imperial_empire_day_kaythree_condition_hasCompleted1stMissionNot2nd(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_197");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_198");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 9);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted2ndMissionNot3rd(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_207");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_208");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_233");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 20);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted3rdMissionNot4th(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_214");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_215");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 31);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted4thMissionNot5th(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_225");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_226");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_237");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 47);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted5thMissionNot6th(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_230");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_231");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_243");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_247");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 57);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_289");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_146"))
        {
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerOneNotTwo(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_148");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_150");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 74);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerTwoNotThree(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_157");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_161");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 76);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerThreeNotFour(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_189");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_253");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 78);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerFourNotFive(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_257");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_259");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 80);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerFiveNotSix(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_263");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_265");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 82);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted6thMission(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_301");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_303");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch8(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_192"))
        {
            if (imperial_empire_day_kaythree_condition_hasCompleted1stMissionNot2nd(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_197");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_198");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 9);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted2ndMissionNot3rd(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_207");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_208");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_233");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 20);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted3rdMissionNot4th(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_214");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_215");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 31);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted4thMissionNot5th(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_225");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_226");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_237");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 47);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted5thMissionNot6th(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_230");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_231");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_243");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_247");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 57);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_289");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_146"))
        {
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerOneNotTwo(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_148");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_150");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 74);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerTwoNotThree(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_157");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_161");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 76);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerThreeNotFour(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_189");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_253");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 78);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerFourNotFive(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_257");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_259");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 80);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompletedEntertainerFiveNotSix(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_263");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_265");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 82);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_hasCompleted6thMission(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_301");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_303");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch9(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_198"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_199");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_200");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 10);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch10(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_200"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_201");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_202");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_205");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 11);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch11(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_202"))
        {
            imperial_empire_day_kaythree_action_grantDomesticsMissionTwo(player, npc);
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionTwo(player, npc);
                string_id message = new string_id(c_stringFile, "s_203");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionTwo(player, npc);
                string_id message = new string_id(c_stringFile, "s_139");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionTwo(player, npc);
                string_id message = new string_id(c_stringFile, "s_141");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionTwo(player, npc);
                string_id message = new string_id(c_stringFile, "s_143");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_205"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionTwo(player, npc);
                string_id message = new string_id(c_stringFile, "s_206");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionTwo(player, npc);
                string_id message = new string_id(c_stringFile, "s_153");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionTwo(player, npc);
                string_id message = new string_id(c_stringFile, "s_159");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionTwo(player, npc);
                string_id message = new string_id(c_stringFile, "s_160");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch20(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_208"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_209");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_210");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 21);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_233"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionThree(player, npc);
                string_id message = new string_id(c_stringFile, "s_234");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionThree(player, npc);
                string_id message = new string_id(c_stringFile, "s_165");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionThree(player, npc);
                string_id message = new string_id(c_stringFile, "s_166");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionThree(player, npc);
                string_id message = new string_id(c_stringFile, "s_167");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch21(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_210"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_211");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_212");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 22);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch22(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_212"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionThree(player, npc);
                string_id message = new string_id(c_stringFile, "s_213");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionThree(player, npc);
                string_id message = new string_id(c_stringFile, "s_162");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionThree(player, npc);
                string_id message = new string_id(c_stringFile, "s_163");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionThree(player, npc);
                string_id message = new string_id(c_stringFile, "s_164");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch31(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_215"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_216");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_217");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_235");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 32);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch32(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_217"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_218");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_219");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_220");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 33);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_235"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_236");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_176");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_178");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_179");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch33(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_219"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_221");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_222");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 34);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_220"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_223");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_172");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_173");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_175");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch34(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_222"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_224");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_168");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_169");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_170");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch47(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_226"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_227");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_228");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 48);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_237"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionFive(player, npc);
                string_id message = new string_id(c_stringFile, "s_238");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionFive(player, npc);
                string_id message = new string_id(c_stringFile, "s_183");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionFive(player, npc);
                string_id message = new string_id(c_stringFile, "s_184");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionFive(player, npc);
                string_id message = new string_id(c_stringFile, "s_185");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch48(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_228"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionFive(player, npc);
                string_id message = new string_id(c_stringFile, "s_229");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionFive(player, npc);
                string_id message = new string_id(c_stringFile, "s_180");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionFive(player, npc);
                string_id message = new string_id(c_stringFile, "s_181");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionFive(player, npc);
                string_id message = new string_id(c_stringFile, "s_182");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch57(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_231"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_232");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_239");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 58);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_243"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_244");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_245");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 64);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_247"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_248");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEnigineeringMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_250");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_251");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_252");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch58(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_239"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_240");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_241");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 59);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch59(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_241"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionThree(player, npc);
                string_id message = new string_id(c_stringFile, "s_242");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEnigineeringMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_186");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_187");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_188");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch64(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_245"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_246");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEnigineeringMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_191");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_204");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_249");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch74(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_150"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEntertainerTwo(player, npc);
                string_id message = new string_id(c_stringFile, "s_155");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch76(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_161"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEntertainerThree(player, npc);
                string_id message = new string_id(c_stringFile, "s_174");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch78(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_253"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEntertainerFour(player, npc);
                string_id message = new string_id(c_stringFile, "s_255");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch80(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_259"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEntertainerFive(player, npc);
                string_id message = new string_id(c_stringFile, "s_261");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch82(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_265"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEntertainerSix(player, npc);
                string_id message = new string_id(c_stringFile, "s_267");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch86(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_193"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_194");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_151");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_295");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_302");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 91);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_195"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_196");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_151");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_295");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_302");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 91);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch87(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_151"))
        {
            if (imperial_empire_day_kaythree_condition_isEntertainer(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_154");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_156");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_190");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 92);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isTrader(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_268");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_270");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_284");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 96);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_295"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_299");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_302"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_308");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch88(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_151"))
        {
            if (imperial_empire_day_kaythree_condition_isEntertainer(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_154");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_156");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_190");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 92);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isTrader(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_268");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_270");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_284");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 96);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_295"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_299");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_302"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_308");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch89(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_140"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_144");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_151");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_295");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_302");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 91);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_147"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_149");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_151");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_295");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_302");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 91);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch90(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_151"))
        {
            if (imperial_empire_day_kaythree_condition_isEntertainer(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_154");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_156");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_190");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 92);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isTrader(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_268");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_270");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_284");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 96);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_295"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_299");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_302"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_308");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch91(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_151"))
        {
            if (imperial_empire_day_kaythree_condition_isEntertainer(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_154");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_156");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_190");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 92);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isTrader(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_268");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_270");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_284");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 96);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_295"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_299");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_302"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_308");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcEndConversationWithMessage(player, pp);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch92(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_156"))
        {
            if (imperial_empire_day_kaythree_condition_isEntertainer(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEntertainerOne(player, npc);
                string_id message = new string_id(c_stringFile, "s_171");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_190"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_256");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_260");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 94);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch94(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_260"))
        {
            if (imperial_empire_day_kaythree_condition_isEntertainerOrTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEntertainerOne(player, npc);
                string_id message = new string_id(c_stringFile, "s_171");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch96(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_270"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_272");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_274");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 97);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("s_284"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionOne(player, npc);
                string_id message = new string_id(c_stringFile, "s_286");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionOne(player, npc);
                string_id message = new string_id(c_stringFile, "s_288");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionOne(player, npc);
                string_id message = new string_id(c_stringFile, "s_291");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionOne(player, npc);
                string_id message = new string_id(c_stringFile, "s_293");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch97(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_274"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_276");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_278");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 98);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch98(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_278"))
        {
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "s_280");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "s_282");
                    }
                    utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 99);
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcSpeak(player, pp);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                    prose_package pp = new prose_package();
                    pp.stringId = message;
                    pp.actor.set(player);
                    pp.target.set(npc);
                    npcEndConversationWithMessage(player, pp);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int imperial_empire_day_kaythree_handleBranch99(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("s_282"))
        {
            if (imperial_empire_day_kaythree_condition_isDomesticsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantDomesticsMissionOne(player, npc);
                string_id message = new string_id(c_stringFile, "s_286");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isEngineeringTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantEngineeringMissionOne(player, npc);
                string_id message = new string_id(c_stringFile, "s_288");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isMunitionsTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantMunitionsMissionOne(player, npc);
                string_id message = new string_id(c_stringFile, "s_291");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (imperial_empire_day_kaythree_condition_isStructuresTrader(player, npc))
            {
                imperial_empire_day_kaythree_action_grantStructuresMissionOne(player, npc);
                string_id message = new string_id(c_stringFile, "s_293");
                utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_DEFAULT;
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if ((!isTangible(self)) || (isPlayer(self)))
        {
            detachScript(self, "conversation.imperial_empire_day_kaythree");
        }
        setCondition(self, CONDITION_CONVERSABLE);
        setCondition(self, CONDITION_INTERESTING);
        return SCRIPT_CONTINUE;
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        setCondition(self, CONDITION_CONVERSABLE);
        setCondition(self, CONDITION_INTERESTING);
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menuInfo) throws InterruptedException
    {
        int menu = menuInfo.addRootMenu(menu_info_types.CONVERSE_START, null);
        menu_info_data menuInfoData = menuInfo.getMenuItemById(menu);
        menuInfoData.setServerNotify(false);
        setCondition(self, CONDITION_CONVERSABLE);
        return SCRIPT_CONTINUE;
    }
    public int OnIncapacitated(obj_id self, obj_id killer) throws InterruptedException
    {
        clearCondition(self, CONDITION_CONVERSABLE);
        detachScript(self, "conversation.imperial_empire_day_kaythree");
        return SCRIPT_CONTINUE;
    }
    public int OnDetach(obj_id self) throws InterruptedException
    {
        clearCondition(self, CONDITION_CONVERSABLE);
        return SCRIPT_CONTINUE;
    }
    public boolean npcStartConversation(obj_id player, obj_id npc, String convoName, string_id greetingId, prose_package greetingProse, string_id[] responses) throws InterruptedException
    {
        Object[] objects = new Object[responses.length];
        System.arraycopy(responses, 0, objects, 0, responses.length);
        return npcStartConversation(player, npc, convoName, greetingId, greetingProse, objects);
    }
    public int OnStartNpcConversation(obj_id self, obj_id player) throws InterruptedException
    {
        if (!holiday.isEmpireDayActive())
        {
            return SCRIPT_OVERRIDE;
        }
        obj_id npc = self;
        if (ai_lib.isInCombat(npc) || ai_lib.isInCombat(player))
        {
            return SCRIPT_OVERRIDE;
        }
        if (imperial_empire_day_kaythree_condition_isRebelPlayer(player, npc))
        {
            doAnimationAction(npc, "backhand_threaten");
            string_id message = new string_id(c_stringFile, "s_50");
            prose_package pp = new prose_package();
            pp.stringId = message;
            pp.actor.set(player);
            pp.target.set(npc);
            chat.chat(npc, player, null, null, pp);
            return SCRIPT_CONTINUE;
        }
        if (imperial_empire_day_kaythree_condition_isNeutralWorkingForRebel(player, npc))
        {
            string_id message = new string_id(c_stringFile, "s_305");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "s_306");
                }
                utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 2);
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcStartConversation(player, npc, "imperial_empire_day_kaythree", null, pp, responses);
            }
            else 
            {
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                chat.chat(npc, player, null, null, pp);
            }
            return SCRIPT_CONTINUE;
        }
        if (imperial_empire_day_kaythree_condition_hasCompleted6thMission(player, npc))
        {
            string_id message = new string_id(c_stringFile, "s_145");
            prose_package pp = new prose_package();
            pp.stringId = message;
            pp.actor.set(player);
            pp.target.set(npc);
            chat.chat(npc, player, null, null, pp);
            return SCRIPT_CONTINUE;
        }
        if (imperial_empire_day_kaythree_condition_hasNotCraftedSupplies(player, npc))
        {
            string_id message = new string_id(c_stringFile, "s_138");
            prose_package pp = new prose_package();
            pp.stringId = message;
            pp.actor.set(player);
            pp.target.set(npc);
            chat.chat(npc, player, null, null, pp);
            return SCRIPT_CONTINUE;
        }
        if (imperial_empire_day_kaythree_condition_isEntertainerWaitingForSignal(player, npc))
        {
            imperial_empire_day_kaythree_action_entertainerSendSignalIncrementCollection(player, npc);
            string_id message = new string_id(c_stringFile, "s_297");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "s_298");
                }
                utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 6);
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcStartConversation(player, npc, "imperial_empire_day_kaythree", null, pp, responses);
            }
            else 
            {
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                chat.chat(npc, player, null, null, pp);
            }
            return SCRIPT_CONTINUE;
        }
        if (imperial_empire_day_kaythree_condition_isChampionKnowsKaythree(player, npc))
        {
            imperial_empire_day_kaythree_action_checkHolidayTimeStampOnPlayer(player, npc);
            string_id message = new string_id(c_stringFile, "s_67");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (imperial_empire_day_kaythree_condition_isTrader(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            boolean hasResponse1 = false;
            if (imperial_empire_day_kaythree_condition_isEntertainer(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse1 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "s_192");
                }
                if (hasResponse1)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "s_146");
                }
                utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 8);
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcStartConversation(player, npc, "imperial_empire_day_kaythree", null, pp, responses);
            }
            else 
            {
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                chat.chat(npc, player, null, null, pp);
            }
            return SCRIPT_CONTINUE;
        }
        if (imperial_empire_day_kaythree_condition_alreadyKnowsKaythree(player, npc))
        {
            string_id message = new string_id(c_stringFile, "s_116");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (imperial_empire_day_kaythree_condition_isTrader(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            boolean hasResponse1 = false;
            if (imperial_empire_day_kaythree_condition_isEntertainer(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse1 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "s_192");
                }
                if (hasResponse1)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "s_146");
                }
                utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 8);
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcStartConversation(player, npc, "imperial_empire_day_kaythree", null, pp, responses);
            }
            else 
            {
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                chat.chat(npc, player, null, null, pp);
            }
            return SCRIPT_CONTINUE;
        }
        if (imperial_empire_day_kaythree_condition_isEnterainerOrTraderAndNeverMetKaythreeIsChampion(player, npc))
        {
            doAnimationAction(npc, "salute2");
            doAnimationAction(player, "salute2");
            string_id message = new string_id(c_stringFile, "s_131");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            boolean hasResponse1 = false;
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse1 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "s_193");
                }
                if (hasResponse1)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "s_195");
                }
                utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 86);
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcStartConversation(player, npc, "imperial_empire_day_kaythree", null, pp, responses);
            }
            else 
            {
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                chat.chat(npc, player, null, null, pp);
            }
            return SCRIPT_CONTINUE;
        }
        if (imperial_empire_day_kaythree_condition_isEntertainerOrTraderAndNeverMetNotChampion(player, npc))
        {
            doAnimationAction(npc, "salute2");
            string_id message = new string_id(c_stringFile, "s_137");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            boolean hasResponse1 = false;
            if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse1 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "s_140");
                }
                if (hasResponse1)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "s_147");
                }
                utils.setScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId", 89);
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                npcStartConversation(player, npc, "imperial_empire_day_kaythree", null, pp, responses);
            }
            else 
            {
                prose_package pp = new prose_package();
                pp.stringId = message;
                pp.actor.set(player);
                pp.target.set(npc);
                chat.chat(npc, player, null, null, pp);
            }
            return SCRIPT_CONTINUE;
        }
        if (imperial_empire_day_kaythree_condition_isChampion(player, npc))
        {
            string_id message = new string_id(c_stringFile, "s_310");
            prose_package pp = new prose_package();
            pp.stringId = message;
            pp.actor.set(player);
            pp.target.set(npc);
            chat.chat(npc, player, null, null, pp);
            return SCRIPT_CONTINUE;
        }
        if (imperial_empire_day_kaythree_condition__defaultCondition(player, npc))
        {
            string_id message = new string_id(c_stringFile, "s_314");
            prose_package pp = new prose_package();
            pp.stringId = message;
            pp.actor.set(player);
            pp.target.set(npc);
            chat.chat(npc, player, null, null, pp);
            return SCRIPT_CONTINUE;
        }
        chat.chat(npc, "Error:  All conditions for OnStartNpcConversation were false.");
        return SCRIPT_CONTINUE;
    }
    public int OnNpcConversationResponse(obj_id self, String conversationId, obj_id player, string_id response) throws InterruptedException
    {
        if (!conversationId.equals("imperial_empire_day_kaythree"))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id npc = self;
        if (!holiday.isEmpireDayActive())
        {
            utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
            npcEndConversation(player);
            return SCRIPT_CONTINUE;
        }
        int branchId = utils.getIntScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
        if (branchId == 2 && imperial_empire_day_kaythree_handleBranch2(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 6 && imperial_empire_day_kaythree_handleBranch6(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 7 && imperial_empire_day_kaythree_handleBranch7(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 8 && imperial_empire_day_kaythree_handleBranch8(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 9 && imperial_empire_day_kaythree_handleBranch9(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 10 && imperial_empire_day_kaythree_handleBranch10(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 11 && imperial_empire_day_kaythree_handleBranch11(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 20 && imperial_empire_day_kaythree_handleBranch20(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 21 && imperial_empire_day_kaythree_handleBranch21(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 22 && imperial_empire_day_kaythree_handleBranch22(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 31 && imperial_empire_day_kaythree_handleBranch31(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 32 && imperial_empire_day_kaythree_handleBranch32(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 33 && imperial_empire_day_kaythree_handleBranch33(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 34 && imperial_empire_day_kaythree_handleBranch34(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 47 && imperial_empire_day_kaythree_handleBranch47(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 48 && imperial_empire_day_kaythree_handleBranch48(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 57 && imperial_empire_day_kaythree_handleBranch57(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 58 && imperial_empire_day_kaythree_handleBranch58(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 59 && imperial_empire_day_kaythree_handleBranch59(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 64 && imperial_empire_day_kaythree_handleBranch64(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 74 && imperial_empire_day_kaythree_handleBranch74(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 76 && imperial_empire_day_kaythree_handleBranch76(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 78 && imperial_empire_day_kaythree_handleBranch78(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 80 && imperial_empire_day_kaythree_handleBranch80(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 82 && imperial_empire_day_kaythree_handleBranch82(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 86 && imperial_empire_day_kaythree_handleBranch86(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 87 && imperial_empire_day_kaythree_handleBranch87(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 88 && imperial_empire_day_kaythree_handleBranch88(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 89 && imperial_empire_day_kaythree_handleBranch89(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 90 && imperial_empire_day_kaythree_handleBranch90(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 91 && imperial_empire_day_kaythree_handleBranch91(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 92 && imperial_empire_day_kaythree_handleBranch92(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 94 && imperial_empire_day_kaythree_handleBranch94(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 96 && imperial_empire_day_kaythree_handleBranch96(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 97 && imperial_empire_day_kaythree_handleBranch97(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 98 && imperial_empire_day_kaythree_handleBranch98(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 99 && imperial_empire_day_kaythree_handleBranch99(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        chat.chat(npc, "Error:  Fell through all branches and responses for OnNpcConversationResponse.");
        utils.removeScriptVar(player, "conversation.imperial_empire_day_kaythree.branchId");
        return SCRIPT_CONTINUE;
    }
}
