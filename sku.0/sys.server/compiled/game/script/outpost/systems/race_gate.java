package script.outpost.systems;

import java.util.Arrays;
import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_community;
import script.library.outpost_systems_community.Finish;
import script.library.outpost_systems_community.Progress;
import script.library.outpost_systems_menu;
import script.library.sui;

/** All gate interactions are read back and recorded on the signed first controller. */
public class race_gate extends outpost_systems_menu
{
    private static final int VISIT = menu_info_types.SERVER_MENU43;
    private static final int STATUS = menu_info_types.SERVER_MENU44;
    private static final int WITHDRAW = menu_info_types.SERVER_MENU45;

    private static Entry gate(obj_id host)
    {
        Entry e = binding(host, "race", "galaxy.contest/1");
        if (e == null || !hasScript(host, "outpost.systems.race_gate") || !isObjectPersisted(host)
            || !isInWorldCell(host) || isMob(host) || !Arrays.asList(e.list("course")).contains(host.toString()))
            return null;
        return e;
    }

    private static obj_id first(Entry e)
    {
        return obj_id.getObjId(Long.parseLong(e.list("course")[0]));
    }

    private static boolean present(Entry e, obj_id station, obj_id player) throws InterruptedException
    {
        return e != null && (atConsole(player, station) || outpost_systems_community.atRaceGate(e.id, player, station));
    }

    private static void status(Entry e, obj_id start, obj_id player)
    {
        Progress mine = outpost_systems_community.raceProgress(e.id, start, player);
        int length = e.list("course").length;
        int closes = Integer.parseInt(e.value("window").split("/")[1]);
        if (mine == null)
            tell(player, "You have no entry in this race. Start at the first gate during race hours.");
        else if (mine.withdrawn)
            tell(player, "Your entry was withdrawn. It cannot record a finish.");
        else if (mine.visited < length)
            tell(player, getCalendarTime() >= closes ? "The race closed before you finished."
                : "Next gate " + (mine.visited + 1) + " of " + length + ". Stay in the same division and use that gate.");
        else if (getCalendarTime() < closes)
            tell(player, "Finish recorded in " + mine.elapsed + " seconds. Rankings open at " + getCalendarTimeStringGMT(closes) + " GMT.");
        else
        {
            Finish result = outpost_systems_community.standing(e.id, start, player);
            if (result != null)
                tell(player, "You placed " + result.rank + " of " + result.finishers + " in " + result.seconds
                    + " seconds. Equal times share a rank.");
        }
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry e = gate(self);
        if (!present(e, self, player))
            return SCRIPT_CONTINUE;
        boolean start = self.equals(first(e));
        offerMenu(e, self, player, menu, VISIT, start ? "Enter race" : "Record race checkpoint");
        offerMenu(e, self, player, menu, STATUS, "My race status");
        if (start)
            offerMenu(e, self, player, menu, WITHDRAW, "Withdraw from race");
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != VISIT && item != WITHDRAW && item != STATUS)
            return SCRIPT_CONTINUE;
        Entry e = gate(self);
        if (!chose(e, self, player, item) || !present(e, self, player))
            return SCRIPT_CONTINUE;
        obj_id start = first(e);
        if (!start.equals(self))
        {
            if (item == WITHDRAW)
                return SCRIPT_CONTINUE;
            dictionary request = new dictionary();
            request.put("player", player);
            request.put("gate", self);
            request.put("pin", e.fingerprint);
            request.put("visit", item == VISIT);
            if (!messageTo(start, "outpostRaceGate", request, 0, false))
                tell(player, "The starting gate is unavailable. Check your status before continuing.");
            return SCRIPT_CONTINUE;
        }
        if (item == STATUS)
        {
            status(e, self, player);
            return SCRIPT_CONTINUE;
        }
        String[] bounds = e.value("window").split("/");
        int now = getCalendarTime();
        int end = Integer.parseInt(bounds[1]);
        if (now < Integer.parseInt(bounds[0]) || now >= end)
        {
            tell(player, "Race registration is closed. Use My race status to check your result.");
            return SCRIPT_CONTINUE;
        }
        Progress current = outpost_systems_community.raceProgress(e.id, start, player);
        boolean enter = item == VISIT;
        if ((enter && current != null) || (!enter && (current == null || current.withdrawn
            || current.visited == e.list("course").length)))
        {
            status(e, self, player);
            return SCRIPT_CONTINUE;
        }
        if (enter && !outpost_systems_community.atRaceGate(e.id, player, self))
        {
            tell(player, "Check your division. This race requires " + ("vehicle".equals(e.value("bracket"))
                ? "the driver of a vehicle." : "an entrant on foot."));
            return SCRIPT_CONTINUE;
        }
        String prompt = enter ? "Start now under " + e.value("rules") + "? Visit " + e.list("course").length
            + " gates in order in the " + e.value("bracket") + " division. Use each gate before "
            + getCalendarTimeStringGMT(end) + " GMT. The shortest time in seconds wins. Ties share rank."
            + " One attempt per character." : "Withdraw now? You cannot restart this race or record a finish.";
        int page = sui.msgbox(self, player, prompt, sui.OK_CANCEL, "Race " + e.value("season"), "outpostRaceDecision");
        remember(e, self, player, page, enter ? "race-enter" : "race-withdraw", "");
        return SCRIPT_CONTINUE;
    }

    public int outpostRaceDecision(obj_id self, dictionary data) throws InterruptedException
    {
        obj_id player = data == null ? null : data.getObjId("player");
        Decision choice = accepted(player, data);
        Entry e = gate(self);
        if (choice == null || !choice.matches(e, self) || !self.equals(first(e)) || !present(e, self, player))
            return SCRIPT_CONTINUE;
        boolean changed = "race-enter".equals(choice.action)
            ? outpost_systems_community.enterRace(e.id, self, player, e.fingerprint)
            : "race-withdraw".equals(choice.action) && outpost_systems_community.withdraw(e.id, self, player);
        if (changed)
            status(e, self, player);
        else
            tell(player, "The race entry did not change. Check your division, time window and current status.");
        return SCRIPT_CONTINUE;
    }

    public int outpostRaceGate(obj_id self, dictionary data) throws InterruptedException
    {
        Entry e = gate(self);
        if (e == null || !self.equals(first(e)) || data == null || !e.fingerprint.equals(data.getString("pin")))
            return SCRIPT_CONTINUE;
        obj_id player = data.getObjId("player");
        obj_id checkpoint = data.getObjId("gate");
        Entry other = gate(checkpoint);
        if (other == null || !e.id.equals(other.id) || !e.fingerprint.equals(other.fingerprint)
            || !present(e, checkpoint, player))
        {
            tell(player, "The gate is no longer available or in reach. Use it again to verify your visit.");
            return SCRIPT_CONTINUE;
        }
        if (data.getBoolean("visit") && !outpost_systems_community.contest(e.id, self, player, checkpoint))
            tell(player, "Checkpoint rejected. Check your gate order, original vehicle and closing time.");
        status(e, self, player);
        return SCRIPT_CONTINUE;
    }
}
