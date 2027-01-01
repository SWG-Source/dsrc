package script.library;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import script.obj_id;

/** The counter follows the original publication from inventory to datapad
 * and back. Recipes, shared copies and stock prize containers are separate. */
final class outpost_ledger_publication extends outpost_ledger
{
    private static final String REGISTER = "outpost.ledgerPublication";
    private outpost_ledger_publication() {}

    private static void field(StringBuilder text, String value)
    {
        if (value == null) text.append("-1:");
        else text.append(value.length()).append(':').append(value);
    }

    private static String edition(obj_id quest, obj_id author) throws InterruptedException
    {
        local(quest);
        need(pgc_quests.PGC_QUEST_HOLOCRON_TEMPLATE.equals(getTemplateName(quest)) &&
            hasScript(quest, "quest.task.pgc.quest_holocron") && !isPlayerQuestRecipe(quest) &&
            !hasObjVar(quest, pgc_quests.PCG_QUEST_SHARED_HOLOCRON_OBJVAR) &&
            same(author, getObjIdObjVar(quest, pgc_quests.PCG_QUEST_CREATOR_ID_OBJVAR)) &&
            !isInSecureTrade(quest), "Use the author's original published holocron.");
        obj_id[] prizes = getContents(quest);
        need(prizes == null || prizes.length == 0, "Remove stock prizes before using this separate deposit.");
        String[] tasks = getPlayerQuestTasks(quest);
        need(tasks != null && tasks.length > 0 && tasks.length <= pgc_quests.PGC_QUEST_MAX_NUM_TASKS,
            "The original publication must have native quest tasks.");
        StringBuilder text = new StringBuilder();
        field(text, code(author));
        field(text, code(quest));
        field(text, getPlayerQuestTitle(quest));
        field(text, getPlayerQuestDescription(quest));
        for (int i = 0; i < tasks.length; ++i)
        {
            field(text, getPlayerQuestTaskTitle(quest, i));
            field(text, getPlayerQuestTaskDescription(quest, i));
        }
        try
        {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder key = new StringBuilder("pgc.");
            for (byte octet : digest)
                key.append(Character.forDigit((octet & 255) >>> 4, 16)).append(Character.forDigit(octet & 15, 16));
            return key.toString();
        }
        catch (NoSuchAlgorithmException unavailable)
        {
            throw new IllegalStateException(unavailable);
        }
    }

    static String unissued(obj_id quest, obj_id author) throws InterruptedException
    {
        directInventory(author, quest);
        need(!hasObjVar(quest, pgc_quests.PCG_QUEST_COMPLETE_OBJVAR) &&
            !hasObjVar(quest, pgc_quests.PCG_QUEST_ACTIVATED_TIME), "Use a fresh publication.");
        return edition(quest, author);
    }

    static String available(obj_id quest, obj_id author) throws InterruptedException
    {
        need(!hasObjVar(quest, REGISTER), "A counter already holds this publication.");
        return unissued(quest, author);
    }

    private static String registration(Book b)
    {
        return b.entry.id + "/" + code(b.host) + "/" + b.value("publication");
    }

    // Only reserve after saving the original funding intent. If the write
    // is interrupted, the same author can resume on the same register.
    static void reserve(Book b, obj_id author) throws InterruptedException
    {
        obj_id quest = b.object("holocron");
        need(b.value("publication").equals(unissued(quest, author)), "Restore the original publication.");
        String register = registration(b);
        if (!hasObjVar(quest, REGISTER))
            need(setObjVar(quest, REGISTER, register), "Retain the original publication for recovery.");
        need(register.equals(binding(quest, REGISTER)), "This publication belongs to another register.");
    }

    private static void original(Book b, obj_id recipient, obj_id quest) throws InterruptedException
    {
        need(b.owns("holocron", quest) && b.owns("draft", quest) && registration(b).equals(binding(quest, REGISTER)) &&
            b.value("publication").equals(edition(quest, b.object("author"))) &&
            same(recipient, pgc_quests.getQuestPlayer(quest)), "Restore the matching holocron and recipient.");
    }

    static void activated(Book b, obj_id player, obj_id quest) throws InterruptedException
    {
        original(b, player, quest);
        obj_id control = getContainedBy(quest);
        need(!b.owns("author", player) && here(control) &&
            pgc_quests.PGC_QUEST_CONTROL_DEVICE_TEMPLATE.equals(getTemplateName(control)) &&
            same(utils.getPlayerDatapad(player), getContainedBy(control)) &&
            same(quest, pgc_quests.getQuestHolocronFromQCD(control)) &&
            !hasObjVar(quest, pgc_quests.PCG_QUEST_COMPLETE_OBJVAR) &&
            hasObjVar(quest, pgc_quests.PCG_QUEST_ACTIVATED_TIME) &&
            getIntObjVar(quest, pgc_quests.PCG_QUEST_ACTIVATED_TIME) > 0 && !isPlayerQuestComplete(quest),
            "Activate the original holocron and register it here before completing it.");
    }

    static boolean completed(Book b) throws InterruptedException
    {
        obj_id quest = b.object("quest");
        original(b, b.object("recipient"), quest);
        // clearQuestHolocron resets counters and returns the original. The
        // finisher is written only after that handoff succeeds.
        if (!hasObjVar(quest, pgc_quests.PCG_QUEST_COMPLETE_OBJVAR))
        {
            need(!isPlayerQuestComplete(quest), "Allow the native completion to finish before cancellation.");
            return false;
        }
        need(b.owns("recipient", getObjIdObjVar(quest, pgc_quests.PCG_QUEST_COMPLETE_OBJVAR)),
            "The native finisher differs from the accepted recipient.");
        return true;
    }
}
