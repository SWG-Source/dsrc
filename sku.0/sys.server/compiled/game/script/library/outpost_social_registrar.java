package script.library;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import script.obj_id;
import script.library.outpost_social.Book;
import script.library.outpost_social_guild.Office;
import script.library.outpost_social_screen.Form;

/** Server-owned SUI commands for a chapter registrar or a single treaty register. */
final class outpost_social_registrar extends outpost_social
{
    private outpost_social_registrar() {}

    private static void note(obj_id actor, String message)
    {
        if (playerHere(actor)) sendSystemMessage(actor, message, null);
    }

    private static String title(int guildId)
    {
        String name = guildGetName(guildId);
        check(guildExists(guildId) && name != null && !name.trim().isEmpty(), "No current guild");
        return name;
    }

    private static int pageLimit() throws InterruptedException
    {
        int count = utils.getIntConfigSetting("GameServer", "suiListLimit");
        count = count == 0 ? sui.MAX_ARRAY_SIZE : Math.min(count, sui.MAX_ARRAY_SIZE);
        check(count >= 3, "The native list needs space for a choice, Previous and Next");
        return count - 2;
    }

    private static void paginate(Form f, int offset, String prefix) throws InterruptedException
    {
        int count = pageLimit(), total = f.commands.size();
        if (offset == 0 && total <= count + 2) return;
        check(offset >= 0 && offset < total, "This page is stale");
        List<String> names = new ArrayList<>(f.labels), actions = new ArrayList<>(f.commands);
        f.labels.clear();
        f.commands.clear();
        if (offset > 0) f.choice("Previous", prefix + Math.max(0, offset - count));
        for (int i = offset; i < Math.min(total, offset + count); ++i) f.choice(names.get(i), actions.get(i));
        if (offset + count < total) f.choice("Next", prefix + (offset + count));
    }

    private static boolean sees(Book b, obj_id actor, obj_id recruit)
    {
        return member(b.amount("guild"), recruit) && b.here(recruit)
            && (actor.equals(recruit) || (canSee(actor, recruit) && canSee(recruit, actor)));
    }

    private static boolean manages(Book b, obj_id actor)
    {
        return outpost_social_guild.leader(b.amount("guild"), actor)
            || outpost_social_guild.officer(b, actor, b.rows.get("chapter/" + identity(actor)), Office.ROSTER);
    }

    private static String office(Office grant)
    {
        switch (grant)
        {
            case MEMBER: return "Member only";
            case ROSTER: return "New member enrollment";
            case FACILITY: return "Facility access";
            case BOTH: return "Enrollment and facility access";
            default: throw new IllegalArgumentException("Unknown office");
        }
    }

    static void chapter(Book b, obj_id actor, Form f)
    {
        int guildId = b.amount("guild");
        if (!member(guildId, actor))
        {
            f.prompt = "This registrar serves current members of its guild.";
            return;
        }
        String key = identity(actor);
        f.prompt = b.has("chapter/" + key)
            ? "Your chapter is " + b.get("chapter/" + key) + ". " + office(Office.valueOf(b.get("office/" + key))) + "."
            : "You have no chapter assignment.";
        if (manages(b, actor)) f.choice("Choose a nearby guild member", "people/0");
        String chapter = b.rows.get("chapter/" + key);
        if (chapter != null)
            f.choice("Check my facility access for " + chapter, "check/0/" + chapter);
        if (outpost_social_guild.leader(guildId, actor))
            f.prompt += " A transfer removes all chapter powers. Assign new powers separately.";
    }

    private static void people(Book b, obj_id actor, Form f, int offset) throws InterruptedException
    {
        check(manages(b, actor), "A roster officer or leader is required");
        boolean leader = outpost_social_guild.leader(b.amount("guild"), actor);
        obj_id[] candidates = getPlayerCreaturesInRange(b.host, INTERACTION);
        TreeMap<String, obj_id> nearby = new TreeMap<>();
        if (candidates != null)
            for (obj_id person : candidates)
                if (sees(b, actor, person) && (leader || !b.has("chapter/" + identity(person))))
                    nearby.put(getPlayerName(person) + " " + identity(person), person);
        f.prompt = nearby.isEmpty() ? "No eligible members are here. Ask them to approach the registrar."
            : "Choose a member who is here with you.";
        for (obj_id person : nearby.values())
            f.choice(getPlayerName(person) + " - " + b.rows.getOrDefault("chapter/" + identity(person), "Unassigned"),
                "person/" + identity(person));
        paginate(f, offset, "people/");
    }

    private static void person(Book b, obj_id actor, obj_id recruit, Form f, int offset) throws InterruptedException
    {
        check(manages(b, actor) && sees(b, actor, recruit), "Return to the registrar with this member");
        String who = identity(recruit), current = b.rows.get("chapter/" + who);
        boolean leader = outpost_social_guild.leader(b.amount("guild"), actor);
        f.prompt = getPlayerName(recruit) + (current == null ? " is unassigned."
            : " belongs to " + current + ". Transferring removes the old office and facility access.");
        if (leader && current != null) f.choice("Change powers in " + current, "powers/" + who);
        for (String entry : b.setting("chapters").split(","))
        {
            String chapter = parts(entry, "@", 2)[0];
            if (!chapter.equals(current) && (leader || (current == null
                && outpost_social_guild.officer(b, actor, chapter, Office.ROSTER))))
                f.choice((current == null ? "Enroll in " : "Transfer to ") + chapter, "confirm/" + who + "/" + chapter);
        }
        paginate(f, offset, "more/" + who + "/");
    }

    static Form rosterAction(Book b, obj_id actor, String[] fields, long number, long version)
        throws InterruptedException
    {
        check(b.here(actor) && member(b.amount("guild"), actor), "Current guild member required");
        b.expect(version);
        String action = fields[0];
        Form f = new Form();
        if ("people".equals(action)) people(b, actor, f, Math.toIntExact(number));
        else if ("check".equals(action))
        {
            String chapter = fields[2];
            check(b.matches("chapter/" + identity(actor), chapter), "Assignment changed");
            obj_id facility = outpost_social_guild.facility(b, chapter);
            boolean approved = outpost_social_guild.enterFacility(b.rule.id, b.host, actor, chapter, facility);
            f.prompt = approved ? "Your current office permits access at this facility."
                : outpost_social_guild.officer(b, actor, chapter, Office.FACILITY)
                ? "Your office includes facility access. The registered facility must check you at its entrance."
                : "Your current office has no access to this facility.";
        }
        else
        {
            obj_id recruit = obj_id.getObjId(number);
            check(sees(b, actor, recruit) && manages(b, actor), "Use the registrar together");
            String name = getPlayerName(recruit), who = identity(recruit);
            if ("person".equals(action) || "more".equals(action))
                person(b, actor, recruit, f, "more".equals(action) ? Math.toIntExact(natural(fields[2])) : 0);
            else if ("powers".equals(action))
            {
                String chapter = b.get("chapter/" + who);
                check(outpost_social_guild.leader(b.amount("guild"), actor), "Current guild leader required");
                f.prompt = "Choose the exact powers for " + name + " in " + chapter + ". This replaces the old office.";
                for (Office grant : Office.values())
                    if (!b.matches("office/" + who, grant.name()))
                        f.choice(office(grant), "office/" + who + "/" + chapter + "/" + grant.name());
            }
            else if ("confirm".equals(action))
            {
                f.prompt = "Move " + name + " to " + fields[2] + " as an ordinary member? Any prior office ends immediately.";
                f.choice("Confirm assignment", "assign/" + who + "/" + fields[2]);
            }
            else if ("assign".equals(action) || "office".equals(action))
            {
                String chapter = fields[2];
                Office power = "office".equals(action) ? Office.valueOf(fields[3]) : Office.MEMBER;
                if ("assign".equals(action))
                    outpost_social_guild.assignChapter(b.rule.id, b.host, actor, recruit, chapter, version);
                else outpost_social_guild.appointOfficer(b.rule.id, b.host, actor, recruit, chapter, power, version);
                note(actor, name + " in " + chapter + " - " + office(power) + ".");
                if (!actor.equals(recruit)) note(recruit, "Your chapter is now " + chapter + ". " + office(power) + ".");
                return null;
            }
            else throw new IllegalArgumentException("No roster choice");
        }
        return f;
    }

    private static int activePeriod(Book b, int side, int ally) throws InterruptedException
    {
        try { return outpost_social_guild.interval(b, side, ally); }
        catch (IllegalArgumentException closed) { return 0; }
    }

    static void treaty(Book b, obj_id player, Form f, int offset) throws InterruptedException
    {
        int guildId = getGuildId(player);
        f.prompt = "This register is for eligible guilds during an approved conflict.";
        if (!member(guildId, player)) return;
        boolean commander = outpost_social_guild.leader(guildId, player);
        if (guildId == b.amount("left") || guildId == b.amount("right"))
        {
            if (!commander) return;
            f.prompt = "Offer a reinforcement treaty to an eligible guild. Its leader must accept before members can enlist.";
            for (String name : b.setting("allies").split(","))
            {
                int other = positive(name);
                int end = activePeriod(b, guildId, other);
                if (end == 0 || b.numOr("pledge/" + name, guildId) != guildId
                    || (b.alive("expires/" + name) && b.numOr("side/" + name, -1) != guildId)) continue;
                if (b.alive("lease/" + name) && b.is("leader/" + name, guildGetLeader(other))
                    && b.is("sponsor/" + name, player))
                    f.choice("View enlisted members of " + title(other), "roll/" + name + "/0");
                else if (b.has("offer/" + name) && b.alive("expires/" + name) && b.is("command/" + name, player))
                    f.choice("Awaiting " + title(other), "waiting/" + name);
                else f.choice("Invite " + title(other) + " until " + getCalendarTimeStringGMT(end) + " GMT", "invite/" + name);
            }
            if (f.commands.isEmpty()) f.prompt = "No eligible guild is available for this conflict period.";
            paginate(f, offset, "treaties/");
            return;
        }
        if (!contains(b.setting("allies").split(","), Integer.toString(guildId))) return;
        int side = (int)b.numOr("side/" + guildId, 0);
        f.prompt = "Your guild has no current invitation or active treaty.";
        if (side == 0 || activePeriod(b, side, guildId) == 0) return;
        if (b.has("offer/" + guildId) && b.alive("expires/" + guildId) && commander
            && b.is("command/" + guildId, guildGetLeader(side)))
        {
            f.prompt = title(side) + " requests reinforcement until "
                + getCalendarTimeStringGMT((int)b.num("expires/" + guildId))
                + " GMT. Accepting locks your guild to that side for this conflict. Each member chooses whether to enlist.";
            f.choice("Accept for my guild", "treaty/" + b.get("offer/" + guildId));
            return;
        }
        if (!b.alive("lease/" + guildId)) return;
        long term = b.num("term/" + guildId);
        if (!outpost_social_guild.deployed(b, player, side, term))
        {
            f.prompt = "Your native war permissions or the treaty do not currently permit enlistment.";
            return;
        }
        if (outpost_social_guild.allyAllowed(b.rule.id, b.host, player, side))
            f.prompt = "You are enlisted with " + title(side) + " until "
                + getCalendarTimeStringGMT((int)b.num("lease/" + guildId)) + " GMT.";
        else if (b.numOr("roster/" + identity(player), side) != side)
            f.prompt = "Your existing pledge is locked to the other side.";
        else
        {
            f.prompt = "Your pledge stays with " + title(side) + " for this conflict. Native war permissions still apply.";
            f.choice("Enlist with " + title(side), "enlist/" + term + "/" + side);
        }
    }

    static Form treatyAction(Book b, obj_id actor, String[] fields, long number, long version)
        throws InterruptedException
    {
        b.expect(version);
        int guildId = getGuildId(actor);
        check(b.here(actor) && member(guildId, actor), "The current guild must confirm membership");
        String action = fields[0];
        Form f = new Form();
        if ("treaties".equals(action)) treaty(b, actor, f, Math.toIntExact(number));
        else if ("invite".equals(action))
        {
            int ally = Math.toIntExact(number);
            outpost_social_guild.offerAlliance(b.rule.id, b.host, actor, ally);
            note(actor, "Invitation recorded for " + title(ally) + ".");
            if (playerHere(guildGetLeader(ally))) note(guildGetLeader(ally), title(guildId)
                + " invited your guild to reinforce them. Review the treaty at the conflict register.");
            return null;
        }
        else if ("waiting".equals(action))
        {
            check(outpost_social_guild.leader(guildId, actor) && b.is("command/" + number, actor)
                && b.alive("expires/" + number), "This invitation is no longer active");
            f.prompt = "Waiting for the leader of " + title(Math.toIntExact(number)) + " until "
                + getCalendarTimeStringGMT((int)b.num("expires/" + number)) + " GMT.";
        }
        else if ("treaty".equals(action))
        {
            outpost_social_guild.acceptAlliance(b.rule.id, b.host, actor, number);
            note(actor, "Treaty accepted. Eligible guild members can now enlist at the register.");
            return null;
        }
        else if ("enlist".equals(action))
        {
            int side = positive(fields[2]);
            check(outpost_social_guild.enlistAlly(b.rule.id, b.host, actor, side, number), "This pledge is no longer available");
            note(actor, "Enlisted with " + title(side) + ".");
            return null;
        }
        else if ("roll".equals(action))
        {
            int ally = Math.toIntExact(number);
            check(outpost_social_guild.leader(guildId, actor) && b.is("sponsor/" + ally, actor)
                && b.numOr("pledge/" + ally, 0) == guildId && b.alive("lease/" + ally)
                && activePeriod(b, guildId, ally) > 0, "The roster is no longer available");
            f.prompt = "Enlisted and currently eligible members of " + title(ally) + ". Select a name to refresh this page.";
            obj_id[] candidates = guildGetMemberIds(ally);
            if (candidates != null)
                for (obj_id who : candidates)
                    if (playerHere(who) && outpost_social_guild.allyAllowed(b.rule.id, b.host, who, guildId))
                        f.choice(getPlayerName(who), "roll/" + ally + "/" + fields[2]);
            if (f.commands.isEmpty()) f.prompt = "No enlisted members of " + title(ally) + " are currently eligible.";
            paginate(f, Math.toIntExact(natural(fields[2])), "roll/" + ally + "/");
        }
        else throw new IllegalArgumentException("No treaty choice");
        return f;
    }
}
