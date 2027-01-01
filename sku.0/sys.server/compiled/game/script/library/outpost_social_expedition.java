package script.library;

import java.util.Arrays;
import java.util.UUID;
import script.dictionary;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_social.Book;
import script.library.outpost_social_screen.Form;
import static script.library.outpost_social.check;
import static script.library.outpost_social.grouped;

/** Camp sharing between enrolled group members on the same authoritative server. */
public abstract class outpost_social_expedition extends outpost_social_personal
{
    private static final String EPOCH = "outpost.social.camp.member";
    private static final String OUTBOUND = "outpost.social.camp.request";
    private static final String INBOUND = "outpost.social.camp.current";

    private static String epoch(obj_id actor) throws InterruptedException
    {
        if (!playerHere(actor) || !actor.isAuthoritative() || !hasScript(actor, "outpost.systems.social_camp")
            || !utils.hasScriptVar(actor, EPOCH)) return null;
        Entry e = route(actor, CAMP);
        String token = utils.getStringScriptVar(actor, EPOCH);
        if (e == null || token == null || !token.startsWith(e.fingerprint + "-")) return null;
        String key = "outpost.extensions." + e.value("scope");
        return hasObjVar(actor, key + ".entry") && e.id.equals(getStringObjVar(actor, key + ".entry"))
            && hasObjVar(actor, key + ".pin") && e.fingerprint.equals(getStringObjVar(actor, key + ".pin"))
            ? token : null;
    }

    static boolean senderActive(Book b) throws InterruptedException
    {
        try { return b.matches("source", epoch(b.who("surveyor"))); }
        catch (IllegalArgumentException | IllegalStateException unavailable) { return false; }
    }

    private static boolean sameGroup(obj_id actor, obj_id peer, obj_id group)
    {
        return !actor.equals(peer) && grouped(group, actor) && grouped(group, peer)
            && !isIgnoring(actor, getPlayerName(peer)) && !isIgnoring(peer, getPlayerName(actor));
    }

    private static boolean canShare(Book b, obj_id camp) throws InterruptedException
    {
        return outpost_social_camp.ownsCamp(b.host, camp) && nearby(b.host, camp, INTERACTION)
            && b.setting("scene").equals(getLocation(camp).area);
    }

    private static void contacts(Book b, Form f) throws InterruptedException
    {
        obj_id actor = b.host;
        obj_id group = getGroupObject(actor);
        if (!grouped(group, actor)) return;
        String me = epoch(actor);
        if (me == null) return;
        obj_id camp = hasObjVar(actor, camping.VAR_PLAYER_CAMP) ? getObjIdObjVar(actor, camping.VAR_PLAYER_CAMP) : null;
        boolean ready = canShare(b, camp);
        obj_id[] members = getGroupMemberIds(group);
        if (members == null) return;
        for (obj_id peer : members)
        {
            if (!sameGroup(actor, peer, group)) continue;
            String other;
            try { other = epoch(peer); }
            catch (IllegalArgumentException | IllegalStateException unavailable) { continue; }
            if (other == null) continue;
            String route = identity(peer) + "/" + identity(group) + "/" + me + "/" + other + "/";
            if (utils.hasScriptVar(peer, INBOUND))
            {
                String[] ticket = utils.getStringArrayScriptVar(peer, INBOUND);
                if (ticket != null && ticket.length == 2 && identity(actor).equals(ticket[0]))
                    f.choice("Recall from " + getPlayerName(peer), "recall/" + route + ticket[1]);
            }
            else if (ready)
                f.choice("Offer my camp to " + getPlayerName(peer), "invite/" + route + identity(camp));
        }
    }

    protected static void campMenu(obj_id host, dictionary data) throws InterruptedException
    {
        if (fromBadge(host, data, CAMP) == null) return;
        if (epoch(host) == null) beginCamp(host);
        synchronizeCamp(host, false);
        Book b = open(host, CAMP);
        Form f = new Form();
        f.prompt = "To share, stand beside your active camp and choose an enrolled group member. "
            + "Only the recipient can add a marker. They may remember the location after you recall it.";
        if (b.has("ticket"))
        {
            if (b.has("closed"))
            {
                f.prompt = "A previous marker still needs removal. Check that your datapad is available.";
                f.choice("Retry removing that marker", "close");
            }
            else
            {
                check(outpost_social_camp.authorized(b), "Invitation no longer active");
                String who = getPlayerName(b.who("surveyor"));
                String deadline = getCalendarTimeStringGMT((int)b.num("until")) + " GMT.";
                if (!b.has("delivered"))
                {
                    f.prompt = who + " offers a temporary camp waypoint until " + deadline
                        + " Accept to add it to your datapad while you remain grouped.";
                    f.choice("Accept and show campsite", "accept");
                    f.choice("Decline this invitation", "close");
                }
                else
                {
                    f.prompt = "You can see the campsite shared by " + who + " until " + deadline;
                    f.choice("Remove this shared waypoint", "close");
                }
            }
        }
        contacts(b, f);
        if (f.commands.isEmpty()) f.prompt += "\nNo offers or eligible recipients are available.";
        display(b, CAMP, host, f, false);
    }

    private static void send(Book b, String command) throws InterruptedException
    {
        String[] row = command.split("/", -1);
        check(row.length == 6 && ("invite".equals(row[0]) || "recall".equals(row[0])), "Invalid camp selection");
        obj_id peer = outpost_social.object(row[1]);
        check(sameGroup(b.host, peer, outpost_social.object(row[2])) && row[3].equals(epoch(b.host))
            && row[4].equals(epoch(peer)), "Open the new group roster");
        if ("invite".equals(row[0])) check(canShare(b, outpost_social.object(row[5])), "Stand at your active camp");
        String nonce = UUID.randomUUID().toString();
        dictionary request = new dictionary();
        request.put("sender", b.host);
        request.put("nonce", nonce);
        String[] values = {nonce, command, Integer.toString(b.now)};
        if (!utils.setScriptVar(b.host, OUTBOUND, values) || !messageTo(peer, "outpostCampTransfer", request, 0, false))
        {
            utils.removeScriptVar(b.host, OUTBOUND);
            throw new IllegalStateException("Cannot reach group member");
        }
    }

    protected static void campResponse(obj_id host, dictionary data) throws InterruptedException
    {
        Book b = open(host, CAMP);
        String command = take(b, CAMP, data);
        if (command == null || !host.equals(sui.getPlayerId(data))) return;
        if ("close".equals(command))
        {
            boolean done = outpost_social_camp.withdrawCamp(b.rule.id, host, host, b.num("ticket"));
            tell(host, done ? "Camp sharing ended." : "Sharing ended. Datapad cleanup is pending.");
        }
        else if ("accept".equals(command))
        {
            heartbeat(b, CAMP);
            boolean done = outpost_social_camp.acceptCamp(b.rule.id, host, b.num("ticket"));
            tell(host, done ? "Shared campsite added to your datapad." : "Check your group, the invitation and free datapad space.");
        }
        else send(b, command);
        synchronizeCamp(host, false);
    }

    /** Read the sender's one live choice. The message itself cannot choose a recipient, camp, action or ticket. */
    protected static void transferCamp(obj_id recipient, dictionary data) throws InterruptedException
    {
        if (data == null || !data.isObjId("sender") || !playerHere(recipient)) return;
        obj_id sender = data.getObjId("sender");
        if (!playerHere(sender) || !sender.isAuthoritative() || !utils.hasScriptVar(sender, OUTBOUND)) return;
        String[] request = utils.getStringArrayScriptVar(sender, OUTBOUND);
        if (request == null || request.length != 3 || !request[0].equals(data.getString("nonce"))) return;
        String[] row = request[1].split("/", -1);
        if (row.length != 6 || !identity(recipient).equals(row[1]) || !utils.removeScriptVar(sender, OUTBOUND)) return;
        try
        {
            Book b = open(recipient, CAMP);
            long sent = outpost_social.natural(request[2]);
            check(b.now >= sent && b.now - sent <= performance.PERFORMANCE_HEARTBEAT_TIME
                && sameGroup(sender, recipient, outpost_social.object(row[2])) && row[3].equals(epoch(sender))
                && row[4].equals(epoch(recipient)), "Group membership changed");
            if ("recall".equals(row[0]))
            {
                check(b.is("surveyor", sender) && b.num("ticket") == outpost_social.natural(row[5]), "Share already closed");
                outpost_social_camp.withdrawCamp(b.rule.id, recipient, sender, b.num("ticket"));
                synchronizeCamp(recipient, false);
                tell(sender, "Camp sharing withdrawn.");
                tell(recipient, "Your group member withdrew their shared campsite.");
            }
            else if ("invite".equals(row[0]))
            {
                long ticket = outpost_social_camp.invite(b, sender, outpost_social.object(row[5]), row[3]);
                synchronizeCamp(recipient, false);
                Book current = open(recipient, CAMP);
                check(current.numOr("ticket", 0) == ticket && outpost_social_camp.authorized(current),
                    "The share expired during delivery");
                tell(sender, "Invitation sent. No camp coordinates have been shared yet.");
                tell(recipient, getPlayerName(sender) + " offers a campsite waypoint. Use your badge to review it.");
            }
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable)
        {
            tell(sender, "The campsite choice could not be confirmed. Check your badge and group.");
        }
    }

    private static void synchronizeCamp(obj_id host, boolean revoke) throws InterruptedException
    {
        Book b = open(host, CAMP);
        boolean connected = live(host) && isPlayerConnected(host);
        if (b.has("ticket"))
        {
            if (connected && !revoke) heartbeat(b, CAMP);
            if (revoke) outpost_social_camp.withdrawCamp(b.rule.id, host, host, b.num("ticket"));
            else outpost_social_camp.sweepCamp(b.rule.id, host);
            b = open(host, CAMP);
        }
        if (connected) heartbeat(b, CAMP);
        if (!b.has("ticket") || b.has("closed"))
        {
            if (utils.hasScriptVar(host, INBOUND)) closeViews(host, CAMP);
            utils.removeScriptVar(host, INBOUND);
        }
        else check(utils.setScriptVar(host, INBOUND, new String[]{b.get("surveyor"), b.get("ticket")}),
            "Cannot expose the active share to its sender");
    }

    protected static void beginCamp(obj_id host) throws InterruptedException
    {
        Book b = open(host, CAMP);
        utils.removeScriptVar(host, OUTBOUND);
        check(utils.setScriptVar(host, EPOCH, b.rule.fingerprint + "-" + UUID.randomUUID()), "No membership session");
        synchronizeCamp(host, false);
    }

    protected static void endCamp(obj_id host) throws InterruptedException
    {
        closeViews(host, CAMP);
        utils.removeScriptVar(host, EPOCH);
        utils.removeScriptVar(host, OUTBOUND);
        synchronizeCamp(host, true);
    }

    protected static void changedGroup(obj_id host, obj_id group, obj_id[] removed) throws InterruptedException
    {
        Book b = open(host, CAMP);
        boolean revoke = b.is("group", group) && removed != null
            && (Arrays.asList(removed).contains(host) || Arrays.asList(removed).contains(b.who("surveyor")));
        closeViews(host, CAMP);
        synchronizeCamp(host, revoke);
    }

    protected static void sweepCamp(obj_id host, dictionary data) throws InterruptedException
    {
        if (woke(host, CAMP, data)) synchronizeCamp(host, false);
    }
}
