package script.outpost.systems;

import script.dictionary;
import script.menu_info;
import script.menu_info_data;
import script.menu_info_types;
import script.obj_id;
import script.string_id;
import script.library.outpost_release;
import script.library.outpost_social_bay;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_civic;
import script.library.outpost_systems_civic.Place;
import script.library.outpost_systems_civic.PollState;
import script.library.outpost_systems_civic.Tally;
import script.library.outpost_systems_civic.Ticket;
import script.library.outpost_systems_menu;
import script.library.sui;
import script.library.utils;

/** Dedicated in-game booth for one reviewed city vote or one physical guild service. */
public class civic_terminal extends outpost_systems_menu
{
    private static final String ENTRY = "outpost.systems.civicId";
    private static final String PANEL = "outpost.systems.sessions.";
    private static final String POLL = "galaxy.ballot/1";
    private static final String SERVICE = "galaxy.reservation/1";
    private static final int QUEUE = menu_info_types.SERVER_MENU43;
    private static final int CLEAR = menu_info_types.SERVER_MENU44;

    static Entry bound(obj_id host)
    {
        String id = getStringObjVar(host, ENTRY);
        Entry e = outpost_release.has(id, POLL) ? outpost_release.require(id, POLL)
            : outpost_release.has(id, SERVICE) ? outpost_release.require(id, SERVICE) : null;
        return e != null && e.fingerprint.equals(getStringObjVar(host, "outpost.systems.civicPin")) ? e : null;
    }

    // A guard survives removal of a routing stamp while a departure is in flight.
    static String launchPolicy(obj_id terminal)
    {
        if (!hasObjVar(terminal, "outpost.social.bay.entry"))
            return hasObjVar(terminal, "outpost.social.bay.guard") ? "" : null;
        String entry = getStringObjVar(terminal, "outpost.social.bay.entry");
        return entry != null ? entry : "";
    }

    public int outpostShipArrival(obj_id self, dictionary params) throws InterruptedException
    {
        String id = launchPolicy(self);
        if (id == null || id.isEmpty() || params == null) return SCRIPT_CONTINUE;
        Entry e = bound(self);
        if (e != null && SERVICE.equals(e.capability))
            try { outpost_social_bay.receiveArrival(id, self, e.id, params); }
            catch (IllegalArgumentException | IllegalStateException ignored) { /* do not release on a stale policy */ }
        return SCRIPT_CONTINUE;
    }

    public int outpostShipWitnessClosed(obj_id self, dictionary params) throws InterruptedException
    {
        String id = launchPolicy(self);
        if (id == null || id.isEmpty() || params == null) return SCRIPT_CONTINUE;
        Entry e = bound(self);
        if (e != null && SERVICE.equals(e.capability))
            try { outpost_social_bay.retireNotice(id, self, e.id, params); }
            catch (IllegalArgumentException | IllegalStateException ignored) { /* keep the unresolved receipt */ }
        return SCRIPT_CONTINUE;
    }

    private static String localized(String key) throws InterruptedException
    {
        int split = key.indexOf(':');
        return utils.packStringId(new string_id(key.substring(0, split), key.substring(split + 1)));
    }

    private static void panel(Entry e, obj_id host, obj_id player, String title, String prompt,
        String[] labels, String action, long request) throws InterruptedException
    {
        String key = PANEL + player;
        utils.removeScriptVar(host, key);
        int page = sui.listbox(host, player, prompt, sui.OK_CANCEL, title, labels, "outpostDecision");
        if (page >= 0 && !utils.setScriptVar(host, key,
            new String[]{e.id, e.fingerprint, Integer.toString(page), action, Long.toString(request)}))
            forceCloseSUIPage(page);
    }

    private static void showPoll(Entry e, obj_id host, obj_id player) throws InterruptedException
    {
        PollState state = outpost_systems_civic.pollState(e.id, host, player);
        if (state == PollState.UNAVAILABLE)
        {
            sui.msgbox(host, player, "No city vote is available here for this character.");
            return;
        }
        String title = localized(e.value("decision"));
        String[] labels = e.list("choices");
        for (int i = 0; i < labels.length; ++i)
            labels[i] = localized(labels[i]);
        if (state == PollState.RECEIPT)
        {
            int choice = outpost_systems_civic.receipt(e.id, host, player);
            if (choice >= 0)
                sui.listbox(host, player, "Your final vote is recorded.", sui.OK_ONLY, title,
                    new String[] {labels[choice]}, "noHandler");
            return;
        }
        if (state == PollState.RESULTS)
        {
            Tally result = outpost_systems_civic.results(e.id, host, player);
            if (result == null)
                return;
            StringBuilder summary = new StringBuilder().append(result.cast).append(" of ")
                .append(result.registered).append(" citizens voted. ");
            if (result.winner >= 0)
                summary.append("Choice ").append(result.winner + 1).append(" leads.");
            else
                summary.append(result.cast < result.quorum ? "Quorum was missed." : "The vote was tied.");
            int[] counts = result.counts();
            for (int i = 0; i < counts.length; ++i)
                summary.append("\nChoice ").append(i + 1).append(" received ").append(counts[i]).append(" votes.");
            sui.listbox(host, player, summary.toString(), sui.OK_ONLY, title, labels, "noHandler");
            return;
        }
        String end = e.value("window").split("/")[1];
        String terms = "Advisory vote. Revision " + e.integer("revision") + ". Quorum " + e.integer("tally")
            + ". Closes " + getCalendarTimeStringGMT(Integer.parseInt(end)) + " GMT. Ties have no winner.";
        if (state == PollState.CALL)
        {
            panel(e, host, player, title, terms + "\nReview the choices. OK freezes the citizen roll and opens voting."
                + " Your own vote is a separate decision.", labels, "open", 0);
            return;
        }
        panel(e, host, player, title, terms + "\nChoose one option. OK records your final answer. Cancel leaves it open.",
            labels, "vote", 0);
    }

    private static void showQueue(Entry e, obj_id host, obj_id player) throws InterruptedException
    {
        Ticket ticket = outpost_systems_civic.reservation(e.id, host, player, false);
        boolean launch = hasScript(host, "outpost.systems.reserved_launch");
        String title = launch ? "Guild launch queue" : "Guild service";
        if (ticket == null)
        {
            if (outpost_systems_civic.canRequest(e.id, host, player))
                panel(e, host, player, title, "One place is available at a time. Confirm your offer outside the service area,"
                    + " then enter before its deadline.", new String[]{"Join the queue"}, "join", 0);
            else
                sui.msgbox(host, player, "This guild service is unavailable.");
            return;
        }
        if (ticket.place == Place.OCCUPIED)
        {
            String instruction = launch ? "Use the ship terminal alone inside the launch area. Choose a ship from your datapad."
                : "Your place is in use.";
            sui.msgbox(host, player, instruction + " Leave the service area to release it.");
            return;
        }
        if (ticket.place == Place.QUEUED)
        {
            panel(e, host, player, title, "Your position is " + ticket.position
                + ". Cancel keeps your place. Check back here for your offer.", new String[]{"Leave the queue"},
                "leave", ticket.serial);
            return;
        }
        String limit = getCalendarTimeStringGMT((int)(ticket.deadline / 1000L)) + " GMT.";
        if (ticket.place == Place.OFFERED)
            panel(e, host, player, title, "Confirm outside the service area and enter by " + limit,
                new String[]{"Confirm this place", "Decline and leave"}, "offer", ticket.serial);
        else
            panel(e, host, player, title, "Your booking is confirmed. Enter by " + limit + " Cancel keeps your booking.",
                new String[]{"Release this booking"}, "leave", ticket.serial);
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry e = bound(self);
        if (e == null)
            return SCRIPT_CONTINUE;
        if (SERVICE.equals(e.capability))
        {
            if (!atConsole(player, self))
                return SCRIPT_CONTINUE;
            if (outpost_systems_civic.inspectClearance(e.id, self, player) > 0)
                offerMenu(e, self, player, menu, CLEAR, "Review empty service area");
            // Keep the real ship selection UI on ITEM_USE.
            if (hasScript(self, "outpost.systems.reserved_launch"))
            {
                offerMenu(e, self, player, menu, QUEUE, "Manage my launch booking");
                return SCRIPT_CONTINUE;
            }
        }
        menu_info_data use = menu.getMenuItemByType(menu_info_types.ITEM_USE);
        if (use == null)
            menu.addRootMenu(menu_info_types.ITEM_USE, null);
        else
            use.setServerNotify(true);
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        Entry e = bound(self);
        if (e == null || !isIdValid(player) || !isPlayer(player))
            return SCRIPT_CONTINUE;
        if (POLL.equals(e.capability) && item == menu_info_types.ITEM_USE)
            showPoll(e, self, player);
        else if (SERVICE.equals(e.capability) && atConsole(player, self))
        {
            boolean launch = hasScript(self, "outpost.systems.reserved_launch");
            if (item == CLEAR && chose(e, self, player, item))
            {
                long serial = outpost_systems_civic.inspectClearance(e.id, self, player);
                if (serial > 0)
                    panel(e, self, player, "Release an empty service area",
                        "Check that the previous use is over. Release occupied booking " + serial
                        + " only after confirming the area is clear.", new String[]{"Confirm clearance"}, "clear", serial);
                else
                    tell(player, "The service area is no longer clear or under your authority.");
            }
            else if ((launch && item == QUEUE && chose(e, self, player, item))
                || (!launch && item == menu_info_types.ITEM_USE))
                showQueue(e, self, player);
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostDecision(obj_id self, dictionary params) throws InterruptedException
    {
        Entry e = bound(self);
        if (e == null || params == null || !params.isInt("pageId") || !params.isObjId("player"))
            return SCRIPT_CONTINUE;
        obj_id player = sui.getPlayerId(params);
        String key = PANEL + player;
        if (!isIdValid(player) || !isPlayer(player) || !utils.hasScriptVar(self, key))
            return SCRIPT_CONTINUE;
        String[] state = utils.getStringArrayScriptVar(self, key);
        if (state == null || state.length != 5 || !e.id.equals(state[0]) || !e.fingerprint.equals(state[1])
            || !Integer.toString(params.getInt("pageId")).equals(state[2]))
            return SCRIPT_CONTINUE;
        if (!utils.removeScriptVar(self, key) || sui.getIntButtonPressed(params) != sui.BP_OK)
            return SCRIPT_CONTINUE;
        String action = state[3];
        if ("open".equals(action))
        {
            if (outpost_systems_civic.callVote(e.id, self, player, state[1]))
                showPoll(e, self, player);
            else
                sui.msgbox(self, player, "The poll could not open. Check the city roll, quorum and closing time.");
            return SCRIPT_CONTINUE;
        }
        String answer = params.getString(sui.LISTBOX_LIST + "." + sui.PROP_SELECTEDROW);
        if (answer == null || !answer.matches("0|[1-9][0-9]?"))
            return SCRIPT_CONTINUE;
        int index = Integer.parseInt(answer);
        long serial = Long.parseLong(state[4]);
        if ("vote".equals(action))
        {
            if (outpost_systems_civic.ballot(e.id, self, player, state[1], index))
                showPoll(e, self, player);
            else
                sui.msgbox(self, player, "No vote was recorded. Reopen the poll to check your eligibility.");
            return SCRIPT_CONTINUE;
        }
        boolean changed = false;
        if ("clear".equals(action) && index == 0)
        {
            String policy = launchPolicy(self);
            if (policy == null)
                changed = outpost_systems_civic.confirmClearance(e.id, self, player, serial);
            else if (!policy.isEmpty())
                try { changed = outpost_social_bay.settleBay(policy, self, e.id, player, serial); }
                catch (IllegalArgumentException | IllegalStateException ignored) { changed = false; }
            if (changed)
                sui.msgbox(self, player, "Clearance confirmed. The previous booking is released.");
        }
        else if ("join".equals(action) && index == 0)
        {
            changed = outpost_systems_civic.reservation(e.id, self, player, true) != null;
            if (changed)
                showQueue(e, self, player);
        }
        else if ("offer".equals(action) && index == 0)
        {
            changed = outpost_systems_civic.confirm(e.id, self, player, state[1], serial);
            if (changed)
                sui.msgbox(self, player, "Your place is confirmed. Enter before the original offer deadline.");
        }
        else if (("offer".equals(action) && index == 1) || ("leave".equals(action) && index == 0))
        {
            changed = outpost_systems_civic.cancel(e.id, self, player, state[1], serial);
            if (changed)
                sui.msgbox(self, player, "Your place is released.");
        }
        if (!changed)
            sui.msgbox(self, player, "Your request could not be applied. Reopen the terminal to check its current status.");
        return SCRIPT_CONTINUE;
    }

    static void initializeService(obj_id self) throws InterruptedException
    {
        Entry e = bound(self);
        if (e == null || !SERVICE.equals(e.capability))
            return;
        if (e.value("release").startsWith("launch@") && !outpost_systems_civic.prepareBay(e.id, self))
            return;
        outpost_systems_civic.wake(e.id, self, null);
    }

    public int OnAttach(obj_id self) throws InterruptedException
    {
        initializeService(self);
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        initializeService(self);
        return SCRIPT_CONTINUE;
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        utils.removeScriptVarTree(self, "outpost.systems.sessions");
        outpost_systems_civic.detachBay(self);
        return SCRIPT_CONTINUE;
    }

    public int outpostExpiry(obj_id self, dictionary params) throws InterruptedException
    {
        Entry e = bound(self);
        if (e != null && SERVICE.equals(e.capability) && params != null && params.getString("stamp") != null)
            outpost_systems_civic.wake(e.id, self, params.getString("stamp"));
        return SCRIPT_CONTINUE;
    }

    public int OnTriggerVolumeEntered(obj_id self, String volume, obj_id actor) throws InterruptedException
    {
        Entry e = bound(self);
        if (e != null && SERVICE.equals(e.capability) && outpost_systems_civic.serviceVolume(e.id).equals(volume))
        {
            Ticket ticket = outpost_systems_civic.reservation(e.id, self, actor, false);
            if (ticket != null && ticket.place == Place.BOOKED
                && outpost_systems_civic.occupy(e.id, self, actor, ticket.fingerprint, ticket.serial))
                sendSystemMessage(actor, "Your guild service place is in use.", null);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnTriggerVolumeExited(obj_id self, String volume, obj_id actor) throws InterruptedException
    {
        Entry e = bound(self);
        if (e != null && SERVICE.equals(e.capability) && outpost_systems_civic.serviceVolume(e.id).equals(volume))
        {
            String policy = launchPolicy(self);
            if (policy == null)
                outpost_systems_civic.departure(e.id, self, actor);
            else if (!policy.isEmpty())
                try { outpost_social_bay.leaveBay(policy, self, e.id, actor); }
                catch (IllegalArgumentException | IllegalStateException ignored) { /* retain occupancy */ }
        }
        return SCRIPT_CONTINUE;
    }
}
