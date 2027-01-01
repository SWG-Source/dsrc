package script.library;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_social.Book;
import script.library.outpost_social_queue.Pair;

/**
 * Trusted board adapter. The object's server event chooses the feature.
 * Player input is a server-mapped row or the text of an authorized stage name or joint inscription.
 */
public abstract class outpost_social_screen extends outpost_systems_menu
{
    protected static final int SLOT = menu_info_types.SERVER_MENU41;
    private static final String ROUTE = "outpost.social.board.entry";
    private static final String SESSION = "outpost.social.board.dialog.";
    private static final String WATCH = "outpost.social.board.timer";
    private static final String AUDIENCE = "outpost.social.board.views";
    private static final String CALLBACK = "outpostSocialSelection";

    private static Book open(obj_id host) throws InterruptedException
    {
        if (!runsOn(host) || !hasObjVar(host, ROUTE) || isMob(host)) return null;
        String id = getStringObjVar(host, ROUTE);
        if (!outpost_release.has(id, "galaxy.extension/1")) return null;
        String feature = outpost_release.require(id, "galaxy.extension/1").value("feature");
        Entry e = outpost_extension.require(id, feature);
        switch (feature)
        {
            case "M008": return new Book(e, host, "guild", "founder", "hall");
            case "M049": return new Book(e, host, "volume", "seconds");
            case "M082": return new Book(e, host, "left", "right", "seconds");
            case "M126": return outpost_social_service.arrangement(e, host);
            case "M229": return outpost_social_disclosure.office(e, host);
            case "M231": return new Book(e, host, "guild", "chapters");
            case "M236": return outpost_social_guild.calendar(e, host);
            case "M393": return outpost_social_guild.conflict(e, host);
            case "M178": return outpost_social_factory.station(e, host);
            case "M237": return outpost_social_queue.line(e, host, false);
            case "M275": return outpost_social_disclosure.publication(e, host);
            case "M279": return new Book(e, host, "volume", "director", "seconds");
            case "M359": return new Book(e, host, "volume", "pit", "left", "right", "starts", "ends");
            case "M397": return outpost_social_queue.line(e, host, true);
            default: return null;
        }
    }

    private static String title(Book b)
    {
        switch (b.rule.value("feature"))
        {
            case "M008": return "Founder's casting";
            case "M049": return "Stage name";
            case "M082": return "Ring registry";
            case "M126": return "Join the band";
            case "M229": return "Public permit";
            case "M231": return "Guild chapters";
            case "M236": return "Show calendar";
            case "M393": return "Reinforcement treaty";
            case "M359": return "Duel gallery";
            case "M178": return "Factory orders";
            case "M237": return "Stage line";
            case "M275": return "Chronicle ratings";
            case "M279": return "Stage spotlight";
            case "M397": return "Duel matching";
            default: throw new IllegalArgumentException("Unknown board");
        }
    }

    static final class Form
    {
        String prompt;
        final List<String> labels = new ArrayList<>();
        final List<String> commands = new ArrayList<>();
        void choice(String label, String command)
        {
            labels.add(label);
            commands.add(command);
        }
    }

    private static Set<String> readers(obj_id host) throws InterruptedException
    {
        String[] raw = utils.hasScriptVar(host, AUDIENCE) ? utils.getStringArrayScriptVar(host, AUDIENCE) : null;
        return raw == null ? new LinkedHashSet<>() : new LinkedHashSet<>(Arrays.asList(raw));
    }

    private static void forget(obj_id host, String viewer, boolean close) throws InterruptedException
    {
        String key = SESSION + viewer;
        if (utils.hasScriptVar(host, key))
        {
            String[] record = utils.getStringArrayScriptVar(host, key);
            utils.removeScriptVar(host, key);
            if (close && record != null && record.length >= 4) forceCloseSUIPage(Integer.parseInt(record[2]));
        }
        Set<String> rows = readers(host);
        if (rows.remove(viewer))
        {
            if (rows.isEmpty()) utils.removeScriptVar(host, AUDIENCE);
            else utils.setScriptVar(host, AUDIENCE, rows.toArray(new String[0]));
        }
    }

    protected static void dismissAll(obj_id host) throws InterruptedException
    {
        Set<String> viewers = readers(host);
        utils.removeScriptVar(host, AUDIENCE);
        for (String player : viewers) forget(host, player, true);
    }

    private static void rememberPage(Book b, obj_id actor, int page, List<String> commands)
        throws InterruptedException
    {
        if (page < 0) return;
        String viewer = identity(actor);
        Set<String> readers = readers(b.host);
        readers.add(viewer);
        String[] values = new String[4 + commands.size()];
        values[0] = b.rule.id;
        values[1] = b.rule.fingerprint;
        values[2] = Integer.toString(page);
        values[3] = Long.toString(b.version);
        for (int i = 0; i < commands.size(); ++i) values[i + 4] = commands.get(i);
        if (!utils.setScriptVar(b.host, SESSION + viewer, values)
            || !utils.setScriptVar(b.host, AUDIENCE, readers.toArray(new String[0])))
        {
            utils.removeScriptVar(b.host, SESSION + viewer);
            forceCloseSUIPage(page);
        }
    }

    protected static void offer(obj_id host, obj_id player, menu_info menu) throws InterruptedException
    {
        Book b = open(host);
        if (b != null && atConsole(player, host)) offerMenu(b.rule, host, player, menu, SLOT, title(b));
    }

    private static long ticket(Book b, obj_id player)
    {
        for (String key : b.rows.keySet())
            if (key.startsWith("wait/") && b.is(key, player)) return outpost_social.natural(key.substring(5));
        return 0;
    }

    private static void showStage(Book b, obj_id player, Form form) throws InterruptedException
    {
        long ticket = ticket(b, player);
        if (b.is("current", player))
        {
            form.prompt = "The stage is yours. You can release it without stopping your performance.";
            form.choice("Release my place", "exit/" + b.get("act"));
        }
        else if (ticket == 0)
        {
            form.prompt = "You'll receive a private invitation when it's your turn. Stay near this board.";
            if (outpost_social_queue.eligible(b, player)) form.choice("Join the line", "join");
        }
        else
        {
            form.prompt = "You're in the line. Keep your place or leave it for someone else.";
            if (b.numOr("invite", 0) == ticket)
            {
                if (b.has("standby")) form.prompt = "You're next when the current set finishes.";
                else
                {
                    form.prompt = "Respond before " + getCalendarTimeStringGMT((int)b.num("until")) + " GMT.";
                    if (b.has("current")) form.choice("Wait for the current set to finish", "hold/" + ticket);
                    else
                    {
                        form.prompt += " Start playing or dancing on stage, then claim your place.";
                        if (outpost_social_queue.onFloor(b, player) && outpost_social_queue.performing(player))
                            form.choice("Claim my place on stage", "play/" + ticket);
                    }
                }
            }
            form.choice("Leave the line", "exit/" + ticket);
        }
    }

    private static void showDuel(Book b, obj_id player, Form form) throws InterruptedException
    {
        long ticket = ticket(b, player);
        if (ticket == 0)
        {
            int rating = outpost_social_queue.rating(player);
            if (rating < 0 || !outpost_social_queue.eligible(b, player))
            {
                form.prompt = "An available guild place and a current PvP rating are required.";
                return;
            }
            form.prompt = "Your PvP rating is " + rating + ". Choose the largest difference you'll accept.";
            for (String band : b.setting("bands").split(","))
                form.choice("Within " + band + " points", "band/" + band);
        }
        else if (b.numOr("left", 0) == ticket || b.numOr("right", 0) == ticket)
        {
            boolean left = b.num("left") == ticket;
            String other = b.get(left ? "right" : "left");
            long pair = b.num("pair");
            if (b.has("handed"))
            {
                form.prompt = "You both accepted. Use the normal duel controls with your opponent.";
                if (!pvpIsDueling(player, b.who("wait/" + other)))
                    form.choice("Withdraw before the duel starts", "exit/" + ticket);
                return;
            }
            form.prompt = "Opponent rating " + b.get("rating/" + other) + ". Offer ends at "
                + getCalendarTimeStringGMT((int)b.num("until")) + " GMT. Both players must accept.";
            if (!b.has(left ? "yesLeft" : "yesRight")) form.choice("Accept this pairing", "yes/" + pair);
            else if (b.has("yesLeft") && b.has("yesRight")) form.choice("Meet on the arena floor", "meet/" + pair);
            else form.prompt += " Waiting for your opponent's answer.";
            form.choice("Decline and leave the line", "no/" + pair);
        }
        else
        {
            form.prompt = "Waiting for someone within " + b.get("band/" + ticket) + " points. Leave to change your range.";
            form.choice("Leave the line", "exit/" + ticket);
        }
    }

    private static boolean carriesRing(Book b, obj_id player) throws InterruptedException
    {
        return isIdValid(player) && (player.equals(outpost_social_consent.ringHolder(b.subject("left")))
            || player.equals(outpost_social_consent.ringHolder(b.subject("right"))));
    }

    private static void showRings(Book b, obj_id player, Form f) throws InterruptedException
    {
        f.prompt = "Wear a registered ring or put it in your main inventory to use this registry.";
        if (!carriesRing(b, player)) return;
        if (b.has("sealed"))
        {
            String line = outpost_social_consent.inscription(b.rule.id, b.host, b.subject("left"), player);
            if (line == null) line = outpost_social_consent.inscription(b.rule.id, b.host, b.subject("right"), player);
            if (line != null) f.prompt = "Both registered rings carry this permanent inscription\n\n" + line;
            return;
        }
        if (b.has("proposal"))
        {
            if (!outpost_social_consent.proposalOpen(b) || !(b.is("first", player) || b.is("second", player))) return;
            boolean second = b.is("second", player);
            f.prompt = (second ? "Review the inscription from " + getPlayerName(b.who("first"))
                : "Waiting for " + getPlayerName(b.who("second")))
                + ". Approval makes this text permanent on both rings, including after a trade.\n\n" + b.get("inscription");
            if (second) f.choice("Approve this exact inscription on both rings", "engrave");
            f.choice(second ? "Decline" : "Withdraw my proposal", "cancel");
            return;
        }
        obj_id first = outpost_social_consent.ringHolder(b.subject("left"));
        obj_id second = outpost_social_consent.ringHolder(b.subject("right"));
        if (!outpost_social_consent.together(b, first, second))
        {
            f.prompt = "Both ring holders must be here together. Each person needs one ring.";
            return;
        }
        if (player.equals(first))
        {
            f.prompt = "Propose the same inscription for both rings. It becomes permanent only after both of you agree.";
            f.choice("Write a proposal for " + getPlayerName(second), "write/" + identity(second));
        }
        else f.prompt = getPlayerName(first) + " can propose an inscription for you to review here.";
    }

    private static void inscription(Book b, obj_id actor, String action, long partner, long revision, dictionary data)
        throws InterruptedException
    {
        b.expect(revision);
        if ("write".equals(action) || "submit".equals(action))
        {
            obj_id other = obj_id.getObjId(partner);
            if (b.has("sealed") || b.has("proposal") || !outpost_social_consent.together(b, actor, other)) return;
            if ("write".equals(action))
            {
                int pid = numericInput(b.host, actor, "Propose this text to " + getPlayerName(other)
                    + ". If accepted, it stays on both rings permanently, even after a trade.",
                    "Ring inscription", CALLBACK, sui.MAX_INPUT_LENGTH);
                rememberPage(b, actor, pid, Arrays.asList("submit/" + partner));
                return;
            }
            outpost_social_consent.proposeRings(b.rule.id, b.host, actor, other, sui.getInputBoxText(data));
            dismissAll(b.host);
            tell(actor, "Proposal sent. Stay at the registry while the other holder reviews it.");
            tell(other, "A new ring inscription is ready. Review it at the registry before leaving.");
            return;
        }
        if (!("engrave".equals(action) || "cancel".equals(action)) || !b.has("proposal")) return;
        boolean approved = "engrave".equals(action);
        outpost_social_consent.answerRings(b.rule.id, b.host, actor, revision, b.get("inscription"), approved);
        dismissAll(b.host);
        String notice = approved ? "Both inscriptions are permanent. Use the registry to read yours."
            : "The proposal was withdrawn. Neither ring was changed.";
        tell(actor, notice);
        obj_id other = b.who(b.is("first", actor) ? "second" : "first");
        if (b.here(other) && carriesRing(b, other)) tell(other, notice);
    }

    private static void choices(Book b, obj_id player, Form f) throws InterruptedException
    {
        String id = b.rule.id;
        obj_id host = b.host;
        switch (b.rule.value("feature"))
        {
            case "M008":
                boolean cast = outpost_social_consent.exhibitView(id, host, player) != null;
                f.prompt = cast ? "The founder approved this likeness for the guild hall."
                    : "No likeness is approved for display.";
                if (cast && outpost_social_exhibit.enabled(b))
                {
                    if (!outpost_social_exhibit.visible(b))
                    {
                        f.prompt += " Everyone in the room can see the casting while you stay nearby.";
                        f.choice("Show the founder's casting", "view");
                    }
                    else if (outpost_social_exhibit.requested(b, player) || b.is("subject", player))
                        f.choice("Put away the casting", "close");
                    else f.prompt += " A visitor is viewing the casting.";
                }
                if (b.subject("founder").equals(player))
                {
                    if (b.is("subject", player)) f.choice("Withdraw my likeness", "remove");
                    else if (outpost_social.member(b.amount("guild"), player) && outpost_social_consent.guildHall(b))
                    {
                        f.prompt += " Casting shares your current face and pose with visitors in this hall until you withdraw.";
                        if (outpost_social_exhibit.enabled(b) && !outpost_social_exhibit.pose(getPosture(player)))
                            f.prompt += " Stand, crouch or sit to approve a pose.";
                        else f.choice("Approve my face and pose", "cast");
                    }
                }
                break;
            case "M049":
                f.prompt = "Choose a name for this act only. Mutes and reports follow the performer.";
                if (!b.inVolume(player)) break;
                if (outpost_social_consent.performing(b))
                {
                    if (b.is("artist", player))
                    {
                        f.choice("Change my stage name", "name");
                        f.choice("End my stage name", "remove/" + b.get("act"));
                    }
                    else
                    {
                        outpost_social_consent.Billing bill = outpost_social_consent.billing(id, host, player);
                        if (bill != null)
                        {
                            f.prompt = "On stage now - " + bill.alias + "\nReport reference " + bill.act + ".";
                            f.choice("Mute this performer on this board", "mute/" + bill.act);
                        }
                        else if (b.has(outpost_social_consent.muteKey(player, b.who("artist"))))
                            f.choice("Unmute this performer on this board", "unmute/" + b.get("act"));
                    }
                }
                else if (outpost_social_consent.playing(player)) f.choice("Use a stage name", "name");
                break;
            case "M082":
                showRings(b, player, f);
                break;
            case "M126":
                f.prompt = "Equip the approved instrument and join the lead's band. Your part starts at the next full measure.";
                if (getInstrumentAudioId(player) == b.amount("instrument") && getPerformanceType(player) == 0)
                    f.choice("Join at the next measure", "request");
                break;
            case "M229":
                outpost_social_disclosure.PublicPermit permit = outpost_social_disclosure.notice(id, host, player);
                f.prompt = permit == null ? "No public notice is available." :
                    permit.number + " - " + permit.zone + "\n" + permit.use + "\nValid until "
                    + getCalendarTimeStringGMT(permit.expires) + " GMT. Revision " + permit.revision + ".";
                if (b.rows.isEmpty() && b.subject("clerk").equals(player) && b.now < b.amount("ends")
                    && outpost_social_disclosure.validClerk(b))
                {
                    f.prompt = b.setting("permit") + " - " + b.setting("zone") + "\n" + b.setting("use")
                        + "\nValid until " + getCalendarTimeStringGMT(b.amount("ends")) + " GMT.";
                    f.choice("Publish this public notice", "post");
                }
                if (b.has("published") && (player.equals(cityGetLeader(b.amount("city"))) || b.subject("clerk").equals(player)))
                    f.choice("Withdraw this permit notice", "remove");
                break;
            case "M236":
                int guild = b.amount("guild");
                f.prompt = "Show calendar";
                if (b.has("posted"))
                {
                    if (outpost_social_guild.current(b, outpost_extension.binding(b.rule)))
                        f.choice("View the upcoming show", "view");
                    else f.prompt = "The booking is unavailable.";
                    if (outpost_social_guild.leader(guild, player)
                        || (b.subject("organizer").equals(player) && outpost_social.member(guild, player)))
                        f.choice("Withdraw this show", "remove");
                }
                else if (b.rows.isEmpty() && b.subject("organizer").equals(player)
                    && outpost_social.member(guild, player) && outpost_social_guild.current(b, outpost_extension.binding(b.rule)))
                    f.choice("Announce " + b.setting("title"), "post");
                else f.prompt = "No upcoming show is posted.";
                break;
            case "M178":
                outpost_social_factory.show(b, player, f, 0);
                break;
            case "M237":
                showStage(b, player, f);
                break;
            case "M275":
                outpost_social_disclosure.Ratings totals = outpost_social_disclosure.discover(id, host, player);
                String who = identity(player);
                f.prompt = totals.count == 0 ? "No published ratings yet." : "Total score " + totals.sum
                    + " from " + totals.count + " ratings.";
                if (b.has("rating/" + who))
                    f.choice("Withdraw my score of " + b.get("rating/" + who), "remove/" + b.get("revision/" + who));
                else if (b.has("held/" + who)) f.prompt += " Your review is awaiting moderation.";
                else if (b.has("eligible/" + who))
                    for (String score : b.setting("ratings").split(","))
                        f.choice("Rate this Chronicle - " + score, "rate/" + b.get("eligible/" + who) + "/" + score);
                else
                {
                    obj_id record = outpost_social_disclosure.recorded(b, player);
                    obj_id finished = isIdValid(record) ? null : outpost_social_disclosure.copyAtBoard(b, player, true);
                    if (isIdValid(record)) f.choice("Verify my recorded completion", "verify/" + identity(record));
                    else if (isIdValid(finished))
                        f.choice("Present my completed holocron", "present/" + identity(finished));
                    else
                    {
                        obj_id copy = outpost_social_disclosure.copyAtBoard(b, player, false);
                        if (isIdValid(copy))
                        {
                            f.prompt += " Tracking saves proof of this completion on your character for this board.";
                            if (outpost_social_disclosure.watching(b, player, copy))
                                f.choice("Stop tracking this copy", "untrack/" + identity(copy));
                            else f.choice("Record my completion when I finish", "track/" + identity(copy));
                        }
                        else f.prompt += " Bring your finished holocron in your main inventory, or return with the quest active.";
                    }
                }
                break;
            case "M279":
                f.prompt = "No active lighting permission.";
                if (b.has("act") && !b.has("revoked"))
                {
                    if (b.subject("director").equals(player) || b.is("artist", player))
                    {
                        f.prompt = "Permission ends on exit, on dance stop or by "
                            + getCalendarTimeStringGMT((int)b.num("until")) + " GMT.";
                        if (b.subject("director").equals(player)) f.choice("Cue spotlight", "cue/" + b.get("act"));
                        f.choice("End spotlight permission", "remove/" + b.get("act"));
                    }
                }
                else if (b.inVolume(player) && hasScript(player, performance.DANCE_HEARTBEAT_SCRIPT)
                    && b.inVolume(b.subject("director")) && !b.subject("director").equals(player))
                {
                    f.prompt = "Allow " + getPlayerName(b.subject("director")) + " to spotlight this dance for up to "
                        + b.setting("seconds") + " seconds. Leaving the stage ends permission.";
                    f.choice("Allow spotlight for this dance", "allow");
                }
                break;
            case "M231":
                outpost_social_registrar.chapter(b, player, f);
                break;
            case "M393":
                outpost_social_registrar.treaty(b, player, f, 0);
                break;
            case "M359":
                outpost_social_gallery.choices(b, player, f);
                break;
            case "M397":
                showDuel(b, player, f);
                break;
            default: throw new IllegalArgumentException("Unavailable social board");
        }
    }

    protected static void choose(obj_id host, obj_id actor) throws InterruptedException
    {
        Book b = open(host);
        if (b == null || !atConsole(actor, host) || !chose(b.rule, host, actor, SLOT)) return;
        maintain(host, null);
        b = open(host);
        if (b == null) return;
        Form form = new Form();
        choices(b, actor, form);
        displayForm(b, actor, form);
    }

    private static void displayForm(Book b, obj_id actor, Form form) throws InterruptedException
    {
        obj_id host = b.host;
        forget(host, identity(actor), true);
        int rows = utils.getIntConfigSetting("GameServer", "suiListLimit");
        if (form.commands.size() > (rows == 0 ? sui.MAX_ARRAY_SIZE : rows))
        {
            // Keep the signed choices and their row mapping together if this shard has a smaller list limit.
            tell(actor, "This board has more choices than the server can display. Please tell the operator.");
            return;
        }
        int page = form.commands.isEmpty()
            ? sui.msgbox(host, actor, form.prompt, CALLBACK)
            : sui.listbox(host, actor, form.prompt, sui.OK_CANCEL, title(b), form.labels.toArray(new String[0]), CALLBACK);
        rememberPage(b, actor, page, form.commands);
        if (page >= 0 && "M393".equals(b.rule.value("feature"))) maintain(host, null);
        if (page >= 0 && (("M082".equals(b.rule.value("feature")) && b.has("sealed"))
            || ("M236".equals(b.rule.value("feature")) && b.has("posted"))))
            arm(b, b.now + (long)performance.PERFORMANCE_HEARTBEAT_TIME);
    }

    private static void pendingMeasure(Book b, obj_id musician) throws InterruptedException
    {
        long due = outpost_social_service.cueMeasure(b.rule.id, b.host, musician);
        dictionary params = new dictionary();
        params.put("player", musician);
        params.put("entry", b.rule.id);
        params.put("pin", b.rule.fingerprint);
        params.put("due", Long.toString(due));
        params.put("receipt", Long.toString(b.next()));
        long wait = due - getGameTime();
        if (wait <= 0 || !messageTo(b.host, "outpostMeasure", params, wait, false))
            tell(musician, "Could not queue the measure. Request a new cue.");
        else tell(musician, "Your part is queued. Keep the same instrument and stay with the band.");
    }

    protected static void measure(obj_id host, dictionary params) throws InterruptedException
    {
        if (params == null || !params.isObjId("player")) return;
        Book b = open(host);
        obj_id musician = params.getObjId("player");
        if (b == null || !b.rule.id.equals(params.getString("entry")) || !b.rule.fingerprint.equals(params.getString("pin"))
            || !"M126".equals(b.rule.value("feature")) || !playerHere(musician)
            || !b.matches("act/" + identity(musician), params.getString("receipt"))) return;
        boolean joined = outpost_social_service.joinMeasure(b.rule.id, host, musician, outpost_social.natural(params.getString("due")));
        tell(musician, joined ? "Your part started with the band." : "That measure passed. Request the next one.");
    }

    private static void meet(Book b, long number, obj_id actor) throws InterruptedException
    {
        if (!b.has("left") || (!b.is("wait/" + b.get("left"), actor) && !b.is("wait/" + b.get("right"), actor))) return;
        Pair match = outpost_social_queue.dispatchDuel(b.rule.id, b.host, number);
        if (match == null)
        {
            tell(actor, "Both players must accept and meet on the floor before the offer expires.");
            return;
        }
        tell(match.left, "Matched with " + getPlayerName(match.right) + ". Use the normal duel controls to begin.");
        tell(match.right, "Matched with " + getPlayerName(match.left) + ". Use the normal duel controls to begin.");
    }

    private static void handle(Book b, obj_id actor, String instruction, long revision, dictionary data)
        throws InterruptedException
    {
        String[] fields = instruction.split("/", -1);
        String action = fields[0];
        long number = fields.length > 1 ? outpost_social.natural(fields[1]) : 0;
        String id = b.rule.id;
        obj_id host = b.host;
        boolean applied = true;
        switch (b.rule.value("feature"))
        {
            case "M008":
                if ("cast".equals(action)) outpost_social_consent.castBronze(id, host, actor, revision);
                else if ("remove".equals(action)) outpost_social_consent.withdrawBronze(id, host, actor, revision);
                else if ("view".equals(action))
                {
                    boolean shown = outpost_social_exhibit.viewCasting(id, host, actor, revision);
                    tell(actor, shown ? "The casting is on display until you put it away or leave the exhibit."
                        : "The casting is unavailable. Check the current approval and display body.");
                    return;
                }
                else if ("close".equals(action)) applied = outpost_social_exhibit.endCasting(id, host, actor, revision);
                else return;
                dismissAll(host);
                break;
            case "M049":
                if ("name".equals(action))
                {
                    b.expect(revision);
                    int pid = numericInput(host, actor, "Enter the name to display for this performance only.",
                        "Stage name", CALLBACK, sui.MAX_INPUT_LENGTH);
                    rememberPage(b, actor, pid, Arrays.asList("alias"));
                    return;
                }
                if ("alias".equals(action))
                {
                    b.expect(revision);
                    outpost_social_consent.stageName(id, host, actor, sui.getInputBoxText(data));
                    dismissAll(host);
                }
                else if ("remove".equals(action))
                {
                    if (!b.is("artist", actor) || b.num("act") != number) return;
                    outpost_social_consent.retireName(id, host, actor, number);
                    dismissAll(host);
                }
                else if ("mute".equals(action) || "unmute".equals(action))
                    outpost_social_consent.muteBill(id, host, actor, number, "mute".equals(action));
                else return;
                break;
            case "M082":
                inscription(b, actor, action, number, revision, data);
                return;
            case "M126":
                if ("request".equals(action)) pendingMeasure(b, actor);
                return;
            case "M229":
                if ("post".equals(action)) outpost_social_disclosure.postPermit(id, host, actor);
                else if ("remove".equals(action)) outpost_social_disclosure.withdrawPermit(id, host, actor, revision);
                else return;
                dismissAll(host);
                break;
            case "M236":
                if ("view".equals(action))
                {
                    if (outpost_social_guild.showSchedule(id, host, actor) < 0) tell(actor, "The show is unavailable.");
                    return;
                }
                if ("post".equals(action)) outpost_social_guild.announce(id, host, actor);
                else if ("remove".equals(action)) applied = outpost_social_guild.cancelShow(id, host, actor);
                else return;
                dismissAll(host);
                break;
            case "M359":
                outpost_social_gallery.reply(b, actor, action);
                return;
            case "M231":
            case "M393":
                Form next = "M231".equals(b.rule.value("feature"))
                    ? outpost_social_registrar.rosterAction(b, actor, fields, number, revision)
                    : outpost_social_registrar.treatyAction(b, actor, fields, number, revision);
                if (next == null) dismissAll(host);
                else displayForm(b, actor, next);
                return;
            case "M178":
                Form order = outpost_social_factory.act(b, actor, fields, number);
                if (order != null) displayForm(b, actor, order);
                return;
            case "M237":
                if ("join".equals(action)) outpost_social_queue.signUp(id, host, actor);
                else if ("hold".equals(action)) applied = outpost_social_queue.confirmStandby(id, host, actor, number);
                else if ("play".equals(action)) applied = outpost_social_queue.acceptStage(id, host, actor, number);
                else if ("exit".equals(action)) outpost_social_queue.leaveStage(id, host, actor, number);
                else return;
                break;
            case "M275":
                if ("track".equals(action) || "untrack".equals(action))
                {
                    boolean enable = "track".equals(action);
                    boolean saved = outpost_social_disclosure.trackChronicle(id, host, actor, obj_id.getObjId(number), enable);
                    tell(actor, saved ? (enable ? "Completion tracking enabled for this copy." : "Tracking stopped.")
                        : "Tracking was unchanged. Check the active holocron and this board.");
                    return;
                }
                if ("verify".equals(action) || "present".equals(action))
                {
                    obj_id original = obj_id.getObjId(number);
                    if ("verify".equals(action)) outpost_social_disclosure.presentCompletion(id, host, actor, original);
                    else outpost_social_disclosure.completedChronicle(id, host, actor, original);
                    tell(actor, "Completion verified. Open the board again to leave a rating.");
                    return;
                }
                if ("rate".equals(action) && fields.length == 3)
                    outpost_social_disclosure.rateChronicle(id, host, actor, number, outpost_social.positive(fields[2]));
                else if ("remove".equals(action)) outpost_social_disclosure.withdrawRating(id, host, actor, actor, number);
                else return;
                dismissAll(host);
                break;
            case "M279":
                if (!"allow".equals(action) && b.numOr("act", 0) != number) return;
                if ("allow".equals(action))
                {
                    b.expect(revision);
                    outpost_social_consent.permitLight(id, host, actor);
                }
                else if ("cue".equals(action)) applied = outpost_social_consent.cueLight(id, host, actor, number);
                else if ("remove".equals(action)) applied = outpost_social_consent.releaseLight(id, host, actor, number);
                else return;
                dismissAll(host);
                break;
            case "M397":
                if ("band".equals(action)) outpost_social_queue.queueDuel(id, host, actor, Math.toIntExact(number));
                else if ("exit".equals(action)) outpost_social_queue.leaveDuel(id, host, actor, number);
                else if ("yes".equals(action)) applied = outpost_social_queue.answerDuel(id, host, actor, number, true);
                else if ("no".equals(action))
                {
                    if (b.numOr("pair", 0) != number || b.has("handed"))
                    {
                        tell(actor, "That pairing has already changed. Check the board.");
                        return;
                    }
                    outpost_social_queue.answerDuel(id, host, actor, number, false);
                    tell(actor, "You declined. Rejoin to request another match.");
                    return;
                }
                else if ("meet".equals(action))
                {
                    meet(b, number, actor);
                    return;
                }
                else return;
                break;
            default: return;
        }
        tell(actor, applied ? title(b) + " updated." : "That choice is no longer available. Open the board again.");
    }

    protected static void respond(obj_id host, dictionary data) throws InterruptedException
    {
        if (data == null || !data.isInt("pageId") || !data.isObjId("player")) return;
        obj_id actor = sui.getPlayerId(data);
        if (!isIdValid(actor)) return;
        String viewer = identity(actor), key = SESSION + viewer;
        if (!utils.hasScriptVar(host, key)) return;
        String[] state = utils.getStringArrayScriptVar(host, key);
        if (state == null || state.length < 4 || !Integer.toString(data.getInt("pageId")).equals(state[2])) return;
        forget(host, viewer, false);
        if (state.length == 4 || !atConsole(actor, host) || sui.getIntButtonPressed(data) != sui.BP_OK) return;
        Book b = open(host);
        if (b == null || !b.rule.id.equals(state[0]) || !b.rule.fingerprint.equals(state[1])) return;
        String command;
        if (state.length == 5 && ("alias".equals(state[4]) || state[4].startsWith("submit/"))) command = state[4];
        else
        {
            String row = data.getString(sui.LISTBOX_LIST + "." + sui.PROP_SELECTEDROW);
            if (row == null || !row.matches("0|[1-9][0-9]*") || outpost_social.natural(row) >= state.length - 4) return;
            command = state[4 + Integer.parseInt(row)];
        }
        try { handle(b, actor, command, outpost_social.natural(state[3]), data); }
        finally { maintain(host, null); }
    }

    private static void pair(Book b) throws InterruptedException
    {
        Pair match = outpost_social_queue.matchDuel(b.rule.id, b.host);
        if (match == null || b.numOr("pair", -1) == match.number) return;
        String notice = "A compatible duel is available. Use the arena board before "
            + getCalendarTimeStringGMT((int)match.until) + " GMT to accept or decline.";
        tell(match.left, notice);
        tell(match.right, notice);
    }

    private static void arm(Book b, long deadline) throws InterruptedException
    {
        if (deadline <= b.now)
        {
            utils.removeScriptVar(b.host, WATCH);
            return;
        }
        String prefix = b.rule.fingerprint + "/";
        if (utils.hasScriptVar(b.host, WATCH))
        {
            String pending = utils.getStringScriptVar(b.host, WATCH);
            if (pending != null && pending.startsWith(prefix))
            {
                long scheduled = outpost_social.natural(pending.substring(prefix.length()));
                // A busy audience cannot postpone an already scheduled check.
                if (scheduled > b.now && scheduled <= deadline) return;
            }
        }
        String stamp = prefix + deadline;
        dictionary params = new dictionary();
        params.put("stamp", stamp);
        if (!utils.setScriptVar(b.host, WATCH, stamp) || !messageTo(b.host, "outpostSocialExpiry", params, deadline - b.now, false))
        {
            utils.removeScriptVar(b.host, WATCH);
            throw new IllegalStateException("Board timer unavailable");
        }
    }

    /** One timer per live decision. Recheck actual state on every action even when a delayed callback was lost. */
    protected static void maintain(obj_id host, String wake) throws InterruptedException
    {
        if (wake != null)
        {
            if (!utils.hasScriptVar(host, WATCH) || !wake.equals(utils.getStringScriptVar(host, WATCH))) return;
            utils.removeScriptVar(host, WATCH);
        }
        Book b;
        try { b = open(host); }
        catch (IllegalArgumentException | IllegalStateException unavailable)
        {
            outpost_social_exhibit.removeDisplay(host);
            throw unavailable;
        }
        if (b == null || !"M008".equals(b.rule.value("feature"))) outpost_social_exhibit.removeDisplay(host);
        if (b == null) return;
        String id = b.rule.id;
        long heartbeat = b.now + (long)performance.PERFORMANCE_HEARTBEAT_TIME;
        long deadline = 0;
        switch (b.rule.value("feature"))
        {
            case "M178":
                outpost_social_factory.reconcile(b);
                return;
            case "M008":
                if (outpost_social_exhibit.visible(b)) deadline = heartbeat;
                break;
            case "M049":
                if (b.has("act") && !outpost_social_consent.performing(b))
                {
                    outpost_social_consent.retireName(id, host, b.who("artist"), b.num("act"));
                    dismissAll(host);
                }
                else if (b.has("act")) deadline = Math.min(b.num("until"), heartbeat);
                break;
            case "M082":
                if (b.has("proposal"))
                {
                    if (outpost_social_consent.proposalOpen(b)) deadline = Math.min(b.num("until"), heartbeat);
                    else
                    {
                        b.rows.clear();
                        b.commit();
                        dismissAll(host);
                    }
                }
                else if (b.has("sealed"))
                {
                    for (String viewer : readers(host))
                    {
                        obj_id holder = outpost_social.object(viewer);
                        if (!b.here(holder) || !carriesRing(b, holder)) forget(host, viewer, true);
                        else deadline = heartbeat;
                    }
                }
                break;
            case "M229":
                if (b.has("published"))
                {
                    if (b.now < b.amount("ends") && outpost_social_disclosure.validClerk(b)
                        && b.is("mayor", cityGetLeader(b.amount("city")))) deadline = b.amount("ends");
                    else dismissAll(host);
                }
                break;
            case "M231":
                if (outpost_social_guild.reconcile(b)) dismissAll(host);
                break;
            case "M393":
                if (!readers(host).isEmpty())
                {
                    for (String field : b.rows.keySet())
                        if (field.startsWith("expires/") || field.startsWith("lease/"))
                        {
                            long expiry = b.num(field);
                            if (expiry > b.now && (deadline == 0 || expiry < deadline)) deadline = expiry;
                        }
                    if (wake != null) dismissAll(host);
                }
                break;
            case "M236":
                if (outpost_social_guild.refreshSchedule(id, host))
                {
                    deadline = window(outpost_extension.binding(b.rule))[1] / 1000L;
                    if (utils.hasScriptVar(host, b.key + ".pages") || !readers(host).isEmpty())
                        deadline = Math.min(deadline, heartbeat);
                }
                else if (b.has("posted")) dismissAll(host);
                break;
            case "M237":
                outpost_social_queue.nextInvitation(id, host);
                b = open(host);
                if (b.has("current")) deadline = heartbeat;
                if (b.has("invite") && b.has("until"))
                    deadline = deadline > 0 ? Math.min(deadline, b.num("until")) : b.num("until");
                break;
            case "M279":
                boolean cleared = outpost_social_consent.sweepLight(id, host);
                if (b.has("act") && !b.has("revoked"))
                {
                    b = open(host);
                    if (b.has("revoked")) dismissAll(host);
                    else deadline = Math.min(b.num("until"), heartbeat);
                }
                if (!cleared) dismissAll(host);
                break;
            case "M359":
                if (outpost_social_gallery.maintain(b)) deadline = Math.min(heartbeat, b.amount("ends"));
                break;
            case "M397":
                pair(b);
                b = open(host);
                if (b.has("pair"))
                {
                    deadline = b.num("until");
                    // Native duels can outlast their introduction window. Keep watching an occupied floor.
                    if (b.has("handed")) deadline = deadline > b.now ? Math.min(deadline, heartbeat) : heartbeat;
                }
                break;
            default: break;
        }
        arm(b, deadline);
    }

    protected static void left(obj_id host, String volume, obj_id actor) throws InterruptedException
    {
        Book b = open(host);
        if (b == null || !isIdValid(actor)) return;
        String feature = b.rule.value("feature"), id = b.rule.id;
        if ("M359".equals(feature))
        {
            if (!b.setting("volume").equals(volume)) return;
            forget(host, identity(actor), true);
            outpost_social_gallery.leave(b, actor);
        }
        else if ("M049".equals(feature) || "M279".equals(feature))
        {
            if (!b.setting("volume").equals(volume)) return;
            forget(host, identity(actor), true);
            if ("M049".equals(feature) && b.is("artist", actor))
            {
                outpost_social_consent.retireName(id, host, actor, b.num("act"));
                dismissAll(host);
            }
            else if ("M279".equals(feature) && b.has("act") && (b.is("artist", actor) || b.subject("director").equals(actor)))
            {
                outpost_social_consent.releaseLight(id, host, actor, b.num("act"));
                dismissAll(host);
            }
        }
        else if ("M237".equals(feature) && outpost_extension.binding(b.rule).value("release").equals(volume))
        {
            if (b.is("current", actor)) outpost_social_queue.leaveStage(id, host, actor, b.num("act"));
        }
        else if ("M397".equals(feature) && outpost_extension.binding(b.rule).value("release").equals(volume))
        {
            long ticket = ticket(b, actor);
            if (ticket > 0) outpost_social_queue.leaveDuel(id, host, actor, ticket);
        }
        else return;
        maintain(host, null);
    }

    protected static void closedSchedule(obj_id host, dictionary params) throws InterruptedException
    {
        Book b = open(host);
        if (b != null && "M236".equals(b.rule.value("feature")) && params != null && params.isInt("pageId"))
            outpost_social_guild.dismissSchedule(b.rule.id, host, params.getInt("pageId"));
    }

    protected static boolean factoryGate(obj_id host, String op, obj_id plan, obj_id related, int count)
        throws InterruptedException
    {
        return outpost_social_factory.transition(host, op, plan, related, count);
    }

    protected static void tearDown(obj_id host) throws InterruptedException
    {
        outpost_social_exhibit.removeDisplay(host);
        outpost_social_gallery.stopFeed(host);
        utils.removeScriptVar(host, WATCH);
        dismissAll(host);
        Book b = open(host);
        if (b == null) return;
        String feature = b.rule.value("feature");
        if ("M049".equals(feature) && b.has("act"))
            outpost_social_consent.retireName(b.rule.id, host, b.who("artist"), b.num("act"));
        if ("M279".equals(feature) && b.has("act"))
            outpost_social_consent.releaseLight(b.rule.id, host, b.who("artist"), b.num("act"));
        if ("M082".equals(feature) && b.has("proposal"))
        {
            b.rows.clear();
            b.commit();
        }
        if ("M236".equals(feature)) outpost_social_guild.hide(b);
    }
}
