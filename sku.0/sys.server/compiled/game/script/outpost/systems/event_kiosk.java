package script.outpost.systems;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.outpost_systems_story;
import script.library.sui;
import script.library.utils;

/** A city-owned visit roster. No props, city budget or building rights are changed. */
public class event_kiosk extends outpost_systems_menu
{
    private static final int JOIN = menu_info_types.SERVER_MENU43;
    private static final int LEAVE = menu_info_types.SERVER_MENU44;
    private static final int CLOSE = menu_info_types.SERVER_MENU45;
    private static final String TIMER = "outpost.systems.eventDeadline";

    private static Entry kiosk(obj_id host)
    {
        Entry e = binding(host, "event", "galaxy.event/1");
        return e != null && !isMob(host) && isObjectPersisted(host) && host.getValue() == e.number("objects") ? e : null;
    }

    private static int end(Entry e)
    {
        return Integer.parseInt(e.value("window").split("/")[1]);
    }

    private static void arm(obj_id host) throws InterruptedException
    {
        Entry e = kiosk(host);
        if (e == null)
            return;
        int remaining = end(e) - getCalendarTime();
        if (remaining <= 0)
        {
            outpost_systems_story.closeEvent(e.id, host, null);
            utils.removeScriptVar(host, TIMER);
            return;
        }
        if (utils.hasScriptVar(host, TIMER) && e.fingerprint.equals(utils.getStringScriptVar(host, TIMER)))
            return;
        dictionary data = new dictionary();
        data.put("pin", e.fingerprint);
        if (utils.setScriptVar(host, TIMER, e.fingerprint) && !messageTo(host, "outpostCloseEvent", data, remaining, false))
            utils.removeScriptVar(host, TIMER);
    }

    public int OnAttach(obj_id self) throws InterruptedException
    {
        arm(self);
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        arm(self);
        return SCRIPT_CONTINUE;
    }

    public int outpostCloseEvent(obj_id self, dictionary data) throws InterruptedException
    {
        Entry e = kiosk(self);
        if (e != null && data != null && e.fingerprint.equals(data.getString("pin")))
        {
            utils.removeScriptVar(self, TIMER);
            arm(self);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry e = kiosk(self);
        if (e == null || !atConsole(player, self))
            return SCRIPT_CONTINUE;
        offerMenu(e, self, player, menu, JOIN, "Join city event");
        offerMenu(e, self, player, menu, LEAVE, "Leave city event");
        int city = e.integer("sponsor");
        if (cityExists(city) && player.equals(cityGetLeader(city)))
            offerMenu(e, self, player, menu, CLOSE, "Close city event");
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != JOIN && item != LEAVE && item != CLOSE)
            return SCRIPT_CONTINUE;
        Entry e = kiosk(self);
        if (!chose(e, self, player, item) || !atConsole(player, self))
            return SCRIPT_CONTINUE;
        arm(self);
        int now = getCalendarTime();
        int start = Integer.parseInt(e.value("window").split("/")[0]);
        if (now >= end(e))
            tell(player, "This event has closed.");
        else if (now < start)
            tell(player, "This event opens at " + getCalendarTimeStringGMT(start) + " GMT.");
        else if (item == CLOSE)
        {
            if (cityExists(e.integer("sponsor")) && player.equals(cityGetLeader(e.integer("sponsor"))))
            {
                int page = sui.msgbox(self, player, "Close " + e.value("event")
                    + " now? All current visits will end. The city and its furnishings stay in place.",
                    sui.OK_CANCEL, "Close city event", "outpostConfirmClosure");
                remember(e, self, player, page, "close-event", "");
            }
        }
        else if (item == JOIN)
        {
            boolean joined = outpost_systems_story.event(e.id, self, player, true);
            tell(player, joined ? "You have a place at this kiosk. Stay nearby and use Leave city event when finished."
                : "No place is available. Check the venue, opening hours and city access.");
        }
        else
        {
            boolean left = outpost_systems_story.event(e.id, self, player, false);
            tell(player, left ? "Your event place is released." : "You have no active place at this kiosk.");
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostConfirmClosure(obj_id self, dictionary data) throws InterruptedException
    {
        obj_id player = data == null ? null : data.getObjId("player");
        Decision choice = accepted(player, data);
        Entry e = kiosk(self);
        if (choice == null || !choice.matches(e, self) || !"close-event".equals(choice.action) || !atConsole(player, self))
            return SCRIPT_CONTINUE;
        boolean closed = outpost_systems_story.closeEvent(e.id, self, player);
        tell(player, closed ? "The event is closed and all visits are released." : "The event could not be closed. Check your office.");
        return SCRIPT_CONTINUE;
    }
}
