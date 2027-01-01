package script.outpost.systems;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.instance;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_combat;
import script.library.outpost_systems_menu;

/** Observe stock instance disconnects and let a returning player check eligibility. Never authorize a warp. */
public class return_watch extends outpost_systems_menu
{
    private static final String SCRIPT = "outpost.systems.return_watch";
    private static final String MANAGER = "systems.instance.instance_manager";
    private static final int STATUS = menu_info_types.SERVER_MENU42;

    private static Entry installed(obj_id host)
    {
        Entry e = binding(host, "return", "galaxy.instance/1");
        return e != null && hasScript(host, SCRIPT) ? e : null;
    }

    private static boolean same(Entry e, obj_id host)
    {
        Entry other = installed(host);
        return e != null && other != null && e.id.equals(other.id) && e.fingerprint.equals(other.fingerprint);
    }

    private static Entry kiosk(obj_id host, obj_id player)
    {
        Entry e = installed(host);
        return e != null && !isMob(host) && !hasScript(host, MANAGER) && isObjectPersisted(host)
            && atConsole(player, host) && same(e, player) ? e : null;
    }

    private static int observe(obj_id player) throws InterruptedException
    {
        Entry e = installed(player);
        if (e == null || !isPlayer(player) || getLocation(player) == null)
            return SCRIPT_CONTINUE;
        obj_id manager = outpost_systems_combat.returnController(e.id, player);
        if (!isIdValid(manager) || !manager.equals(instance.getAreaInstanceController(player)) || !same(e, manager))
            return SCRIPT_CONTINUE;
        dictionary report = new dictionary();
        report.put("player", player);
        report.put("pin", e.fingerprint);
        report.put("observed", getCalendarTime());
        report.put("start", instance.getInstanceStartTime(manager));
        report.put("owner", instance.getInstanceOwner(manager));
        messageTo(manager, "outpostReturnObserved", report, 0, false);
        return SCRIPT_CONTINUE;
    }

    public int OnImmediateLogout(obj_id self) throws InterruptedException
    {
        return observe(self);
    }

    public int OnLogout(obj_id self) throws InterruptedException
    {
        return observe(self);
    }

    public int outpostReturnObserved(obj_id self, dictionary data) throws InterruptedException
    {
        Entry e = installed(self);
        if (e == null || !hasScript(self, MANAGER) || data == null || !e.fingerprint.equals(data.getString("pin"))
            || data.getInt("start") != instance.getInstanceStartTime(self))
            return SCRIPT_CONTINUE;
        obj_id owner = instance.getInstanceOwner(self);
        obj_id player = data.getObjId("player");
        if (isIdValid(owner) && owner.equals(data.getObjId("owner")) && isIdValid(player))
            outpost_systems_combat.reserveReturn(e.id, self, player, data.getInt("observed"));
        return SCRIPT_CONTINUE;
    }

    public int endInstanceSession(obj_id self, dictionary data) throws InterruptedException
    {
        Entry e = installed(self);
        if (e != null && hasScript(self, MANAGER))
            outpost_systems_combat.endReturns(e.id, self);
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry e = kiosk(self, player);
        if (e != null)
            offerMenu(e, self, player, menu, STATUS, "Check my instance return");
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != STATUS)
            return SCRIPT_CONTINUE;
        Entry e = kiosk(self, player);
        if (!chose(e, self, player, item))
            return SCRIPT_CONTINUE;
        obj_id manager = outpost_systems_combat.returnController(e.id, player);
        if (!isIdValid(manager) || !same(e, manager))
        {
            tell(player, "No matching active instance was available. Check this character's daily lockout.");
            return SCRIPT_CONTINUE;
        }
        dictionary request = new dictionary();
        request.put("player", player);
        request.put("kiosk", self);
        request.put("pin", e.fingerprint);
        if (!messageTo(manager, "outpostReturnStatus", request, 0, false))
            tell(player, "The instance manager could not be reached.");
        return SCRIPT_CONTINUE;
    }

    public int outpostReturnStatus(obj_id self, dictionary data) throws InterruptedException
    {
        if (data == null || !hasScript(self, MANAGER))
            return SCRIPT_CONTINUE;
        obj_id player = data.getObjId("player");
        Entry e = kiosk(data.getObjId("kiosk"), player);
        if (e == null || !e.fingerprint.equals(data.getString("pin")) || !same(e, self))
            return SCRIPT_CONTINUE;
        boolean ready = self.equals(outpost_systems_combat.returnController(e.id, player))
            && outpost_systems_combat.returnEligible(e.id, self, player);
        tell(player, ready ? "Return checks currently pass for " + e.value("zone")
            + ". Use its regular entrance. The instance manager decides admission."
            : "Return unavailable. Check the reconnect window, original party, combat status and available room.");
        return SCRIPT_CONTINUE;
    }
}
