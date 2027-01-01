package script.library;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import script.obj_id;
import script.string_id;
import script.library.outpost_release.Entry;

/** Server-driven dialogue, native quest offers and an event kiosk. */
public final class outpost_systems_story extends outpost_systems
{
    private outpost_systems_story() {}

    private static final String SESSION = "outpost.systems.conversations.";
    private static final String SEQUENCE = "outpost.systems.conversationSequence";

    private static boolean eligible(String guard, obj_id player) throws InterruptedException
    {
        if ("always".equals(guard))
            return true;
        String[] predicate = parts(guard, "=", 2);
        if ("skill".equals(predicate[0]))
            return hasSkill(player, predicate[1]);
        if ("slot".equals(predicate[0]))
            return hasCompletedCollectionSlot(player, predicate[1]);
        if ("active".equals(predicate[0]))
            return groundquests.isValidQuestName(predicate[1]) && groundquests.isQuestActive(player, predicate[1]);
        if ("complete".equals(predicate[0]))
            return groundquests.isValidQuestName(predicate[1]) && groundquests.hasCompletedQuest(player, predicate[1]);
        return false;
    }

    private static boolean speaking(Entry e, obj_id npc, obj_id player) throws InterruptedException
    {
        return runsOn(npc) && !isPlayer(npc) && isMob(npc) && !isDead(npc) && !isIncapacitated(npc)
            && nearby(player, npc, INTERACTION) && !ai_lib.isInCombat(player) && !ai_lib.isInCombat(npc)
            && exact(e, "speaker", getTemplateName(npc)) && exact(e, "entry", getStringObjVar(npc, "outpost.systems.node"))
            && e.integer("revision") == getIntObjVar(npc, "outpost.systems.dialogueRevision");
    }

    /** One greeting followed by visible response slots and their terminal lines. */
    public static boolean dialogue(String id, obj_id npc, obj_id player) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.dialogue/1");
        if (!speaking(e, npc, player))
            return false;
        String[] replies = e.list("replies");
        String[] guards = e.list("guards");
        if (replies.length != guards.length || replies.length != e.list("exits").length)
            return false;
        List<string_id> shown = new ArrayList<>();
        List<String> pin = new ArrayList<>();
        long sequence = utils.hasScriptVar(npc, SEQUENCE) ? Math.addExact(utils.getLongScriptVar(npc, SEQUENCE), 1L) : 1L;
        String conversation = "outpost_" + getGameTime() + "_" + sequence;
        pin.add(conversation);
        pin.add(e.id);
        pin.add(e.fingerprint);
        for (int i = 0; i < replies.length; ++i)
            if (eligible(guards[i], player))
            {
                shown.add(line(replies[i]));
                pin.add(Integer.toString(i));
            }
        String key = SESSION + identity(player);
        if (shown.isEmpty() || !utils.setScriptVar(npc, SEQUENCE, sequence)
            || !utils.setScriptVar(npc, key, pin.toArray(new String[0])))
            return false;
        if (npcStartConversation(player, npc, conversation, line(e.value("lines")), shown.toArray(new string_id[0])))
            return true;
        utils.removeScriptVar(npc, key);
        return false;
    }

    /** Consume the displayed session before rechecking eligibility and presenting a final line. */
    public static boolean reply(String id, obj_id npc, String conversation, obj_id player, string_id response)
        throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.dialogue/1");
        if (!runsOn(npc) || !isIdValid(player))
            return false;
        String key = SESSION + identity(player);
        if (!utils.hasScriptVar(npc, key))
            return false;
        String[] pin = utils.getStringArrayScriptVar(npc, key);
        if (pin == null || pin.length < 4 || !pin[0].equals(conversation) || !utils.removeScriptVar(npc, key))
            return false;
        if (e.id.equals(pin[1]) && e.fingerprint.equals(pin[2]) && speaking(e, npc, player)
            && isInNpcConversation(player) && response != null)
        {
            String[] replies = e.list("replies");
            String[] guards = e.list("guards");
            String[] exits = e.list("exits");
            for (int i = 3; i < pin.length; ++i)
            {
                int index = Integer.parseInt(pin[i]);
                if (index >= 0 && index < replies.length && index < guards.length && index < exits.length
                    && line(replies[index]).equals(response) && eligible(guards[index], player))
                    return npcEndConversationWithMessage(player, line(exits[index]));
            }
        }
        if (live(player) && isInNpcConversation(player))
            npcEndConversation(player);
        return false;
    }

    public static void forgetDialogue(String id, obj_id npc, obj_id player) throws InterruptedException
    {
        outpost_release.require(id, "galaxy.dialogue/1");
        if (runsOn(npc) && isIdValid(player))
            utils.removeScriptVar(npc, SESSION + identity(player));
    }

    /** Only offer through native acceptance. Progress, objectives and settlement stay in the quest engine. */
    public static boolean quest(String id, obj_id issuer, obj_id player) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.quest/1");
        String name = e.value("quest");
        if (!runsOn(issuer) || !nearby(player, issuer, INTERACTION) || isPlayer(issuer) || ai_lib.isInCombat(player)
            || (isMob(issuer) && (isDead(issuer) || isIncapacitated(issuer) || ai_lib.isInCombat(issuer)))
            || !exact(e, "issuer", getTemplateName(issuer))
            || e.integer("revision") != getIntObjVar(issuer, "outpost.systems.questRevision")
            || !exact(e, "scope", "character") || !exact(e, "events", "engine") || !exact(e, "repeat", "once")
            || !exact(e, "abandon", "journal") || !exact(e, "settlement", "engine")
            || groundquests.isQuestDisabled(name))
            return false;
        int q = groundquests.getQuestIdFromString(name);
        if (q == groundquests.INVALID_QUEST || !("quest/" + name).equals(questGetQuestName(q))
            || !questDoesUseAcceptanceUI(q) || questIsQuestForceAccept(q) || !questIsQuestAbandonable(q)
            || questIsQuestActive(q, player) || questIsQuestComplete(q, player) || questCanActivateQuest(q, player) != 0)
            return false;
        String[] tasks = e.list("objectives");
        for (String task : tasks)
            if (groundquests.getTaskId(q, task) < 0)
                return false;
        for (String checkpoint : e.list("checkpoints"))
            if (!contains(tasks, checkpoint))
                return false;
        groundquests.requestGrantQuest(q, player, issuer);
        return true;
    }

    private static final String EVENT = "outpost.systems.event";

    private static boolean kiosk(Entry e, obj_id host)
    {
        return runsOn(host) && !isMob(host) && exact(e, "objects", identity(host))
            && exact(e, "phases", "open-close") && exact(e, "cleanup", "release-admissions");
    }

    private static boolean available(Entry e, obj_id host, obj_id visitor) throws InterruptedException
    {
        int sponsor = e.integer("sponsor");
        return playerHere(visitor) && open(e, clock()) && cityExists(sponsor) && !city.isCityBanned(visitor, sponsor)
            && getLocatedInCityId(host) == sponsor
            && getLocatedInCityId(visitor) == sponsor && nearby(visitor, host, INTERACTION)
            && atRegion(host, e.list("venue")) && atRegion(visitor, e.list("venue"));
    }

    /** A visit starts only on opt-in. No player is carried into a replacement period. */
    public static boolean event(String id, obj_id host, obj_id visitor, boolean join) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.event/1");
        if (!kiosk(e, host) || !isIdValid(visitor))
            return false;
        if (clock() >= window(e)[1])
        {
            closeEvent(id, host, null);
            return false;
        }
        List<String> rows = new ArrayList<>(Arrays.asList(read(host, EVENT, e)));
        if (rows.isEmpty())
            rows.add("open");
        if (!"open".equals(rows.get(0)))
            return false;
        String actor = identity(visitor);
        if (!join)
        {
            if (!rows.remove(actor))
                return false;
        }
        else
        {
            if (!available(e, host, visitor) || !exact(e, "permissions", "visit"))
                return false;
            if (rows.contains(actor))
                return true;
            // A disconnected visitor or one who left the kiosk cannot hold its last place.
            if (rows.size() - 1 >= e.integer("capacity"))
                for (int i = rows.size() - 1; i > 0; --i)
                    if (!available(e, host, obj_id.getObjId(Long.parseLong(rows.get(i)))))
                        rows.remove(i);
            if (rows.size() - 1 >= e.integer("capacity"))
                return false;
            rows.add(actor);
        }
        save(host, EVENT, e, rows.toArray(new String[0]));
        return true;
    }

    /** Recheck the current lease at the point of use. No re-admission by querying. */
    public static boolean admitted(String id, obj_id host, obj_id visitor) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.event/1");
        if (!kiosk(e, host) || !isIdValid(visitor))
            return false;
        if (!available(e, host, visitor))
        {
            event(id, host, visitor, false);
            return false;
        }
        String[] rows = read(host, EVENT, e);
        return rows.length > 1 && "open".equals(rows[0]) && contains(rows, identity(visitor));
    }

    /** Automatic expiry or an explicit cancellation by the current sponsoring mayor. */
    public static boolean closeEvent(String id, obj_id host, obj_id mayor)
    {
        Entry e = outpost_release.require(id, "galaxy.event/1");
        if (!kiosk(e, host))
            return false;
        if (clock() < window(e)[1] && (!nearby(mayor, host, INTERACTION) || !cityExists(e.integer("sponsor"))
            || !mayor.equals(cityGetLeader(e.integer("sponsor")))))
            return false;
        String[] rows = read(host, EVENT, e);
        if (rows.length != 1 || !"closed".equals(rows[0]))
            save(host, EVENT, e, "closed");
        return true;
    }
}
