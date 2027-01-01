package script.outpost.systems;

import script.dictionary;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_civic;
import script.library.outpost_social_bay;
import script.library.space_transition;
import script.library.space_utils;
import script.library.utils;

/**
 * Exclusive launch handler for an operator-installed, single-pilot guild terminal.
 * Do not attach this alongside a second launch handler. The inherited native
 * terminal installs its own launch table and retains all ordinary ship checks.
 */
public final class reserved_launch extends script.space.terminal.terminal_space
{
    private static final String SCRIPT = "outpost.systems.reserved_launch";
    private static final String DISPATCH = "outpost.systems.launch.dispatch";

    public int OnAttach(obj_id self) throws InterruptedException
    {
        requestPreloadCompleteTrigger(self);
        return SCRIPT_CONTINUE;
    }

    @Override
    public int OnPreloadComplete(obj_id self) throws InterruptedException
    {
        int result = super.OnPreloadComplete(self);
        if (terminal(self) != null)
            civic_terminal.initializeService(self);
        return result;
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        utils.removeScriptVar(self, DISPATCH);
        outpost_systems_civic.detachBay(self);
        return SCRIPT_CONTINUE;
    }

    private static void decline(obj_id player, String reason)
    {
        if (isIdValid(player) && exists(player) && isPlayer(player) && isPlayerConnected(player))
            sendSystemMessage(player, reason, null);
    }

    private static Entry terminal(obj_id self)
    {
        if (!isIdValid(self) || !self.equals(getSelf()) || getGameObjectType(self) != GOT_terminal_space
            || !hasScript(self, SCRIPT) || !hasScript(self, "outpost.systems.civic_terminal")
            || hasScript(self, "space.terminal.terminal_space") || isSpaceScene())
            return null;
        Entry e = civic_terminal.bound(self);
        return e != null && "galaxy.reservation/1".equals(e.capability) ? e : null;
    }

    private static boolean solo(obj_id pilot, obj_id[] guests)
    {
        return isIdValid(pilot) && (guests == null || guests.length == 0
            || (guests.length == 1 && pilot.equals(guests[0])));
    }

    private static obj_id ownShip(obj_id pilot, obj_id device) throws InterruptedException
    {
        if (!isIdValid(device) || !device.isLoaded() || !device.isAuthoritative()
            || device.isBeingDestroyed() || !exists(device) || isInSecureTrade(device)
            || getGameObjectType(device) != GOT_data_ship_control_device)
            return null;
        obj_id datapad = utils.getPlayerDatapad(pilot);
        obj_id registered = getOwner(device);
        if (!isIdValid(datapad) || !pilot.equals(getContainedBy(datapad)) || !datapad.equals(getContainedBy(device))
            || (isIdValid(registered) && !pilot.equals(registered)))
            return null;
        obj_id[] contents = getContents(device);
        if (contents == null || contents.length != 1)
            return null;
        obj_id ship = space_transition.getShipFromShipControlDevice(device);
        return isIdValid(ship) && ship.equals(contents[0]) && ship.isLoaded() && ship.isAuthoritative()
            && !ship.isBeingDestroyed() && exists(ship) && pilot.equals(getOwner(ship))
            && device.equals(getContainedBy(ship)) && space_utils.isShip(ship)
            && !isInSecureTrade(ship) ? ship : null;
    }

    private static long booking(Entry e, obj_id self, obj_id pilot) throws InterruptedException
    {
        if (e == null)
            return 0;
        long serial = outpost_systems_civic.occupiedSerial(e.id, self, pilot);
        if (serial <= 0)
            return 0;
        float distance = getDistance(pilot, self);
        return distance >= 0 && distance <= TERMINAL_USE_DISTANCE ? serial : 0;
    }

    @Override
    public int OnAboutToLaunchIntoSpace(obj_id self, obj_id player, obj_id device, obj_id[] guests,
        String planet, String point) throws InterruptedException
    {
        if (!solo(player, guests) || (planet != null && !planet.isEmpty()) || (point != null && !point.isEmpty()))
        {
            decline(player, "This guild bay supports solo space launches only.");
            return SCRIPT_CONTINUE;
        }
        Entry e = terminal(self);
        long ticket = booking(e, self, player);
        if (ticket <= 0 || utils.hasScriptVar(self, DISPATCH))
        {
            decline(player, "Use Manage my launch booking, confirm outside the bay and enter alone before launch.");
            return SCRIPT_CONTINUE;
        }
        obj_id ship = ownShip(player, device);
        location space = utils.getLocationScriptVar(self, "space.loc.space");
        location ground = utils.getLocationScriptVar(self, "space.loc.ground");
        if (!isIdValid(ship) || !valid(space) || !valid(ground) || !ground.area.equals(getCurrentSceneName()))
        {
            decline(player, "A ship in your own datapad and a configured launch point are required.");
            return SCRIPT_CONTINUE;
        }
        // Only the immediate virtual call from the inherited stock callback can complete this dispatch.
        if (!utils.setScriptVar(self, DISPATCH, new String[]{e.id, e.fingerprint, Long.toString(ticket),
            player.toString(), device.toString(), ship.toString()}))
            return SCRIPT_CONTINUE;
        try
        {
            return super.OnAboutToLaunchIntoSpace(self, player, device, new obj_id[0], planet, point);
        }
        finally
        {
            utils.removeScriptVar(self, DISPATCH);
        }
    }

    private static boolean authorizeLaunch(Entry e, obj_id terminal, obj_id pilot, obj_id ship,
        String destination, long serial) throws InterruptedException
    {
        String policy = civic_terminal.launchPolicy(terminal);
        if (policy == null) return outpost_systems_civic.dispatchOnce(e.id, terminal, pilot, serial);
        if (policy.isEmpty()) return false;
        try { return outpost_social_bay.dispatchBay(policy, terminal, e.id, pilot, ship, destination, serial); }
        catch (IllegalArgumentException | IllegalStateException stale) { return false; }
    }

    private static boolean valid(location loc)
    {
        return loc != null && loc.area != null && !loc.area.isEmpty()
            && Float.isFinite(loc.x) && Float.isFinite(loc.y) && Float.isFinite(loc.z);
    }

    @Override
    public void launch(obj_id player, obj_id ship, obj_id[] guests, location destination, location ground)
        throws InterruptedException
    {
        obj_id self = getSelf();
        Entry e = terminal(self);
        if (e == null || !solo(player, guests) || !isIdValid(ship) || !utils.hasScriptVar(self, DISPATCH))
            return;
        String[] binding = utils.getStringArrayScriptVar(self, DISPATCH);
        utils.removeScriptVar(self, DISPATCH);
        location space = utils.getLocationScriptVar(self, "space.loc.space");
        location origin = utils.getLocationScriptVar(self, "space.loc.ground");
        long serial = booking(e, self, player);
        if (binding == null || binding.length != 6 || !e.id.equals(binding[0]) || !e.fingerprint.equals(binding[1])
            || serial <= 0 || !Long.toString(serial).equals(binding[2]) || !player.toString().equals(binding[3])
            || !binding[5].equals(ship.toString()) || !ship.equals(ownShip(player, obj_id.getObjId(Long.parseLong(binding[4]))))
            || !valid(destination) || !valid(space) || !space.area.equals(destination.area)
            || !valid(ground) || !valid(origin) || !ground.area.equals(origin.area)
            || origin.x != ground.x || origin.y != ground.y || origin.z != ground.z
            || !authorizeLaunch(e, self, player, ship, destination.area, serial))
        {
            decline(player, "The booking, ship or bay changed before launch. Check the terminal again.");
            return;
        }
        super.launch(player, ship, new obj_id[0], destination, ground);
    }

    // The legacy selector and ground-to-ground routes lack a live, ticket-bound native offer.
    @Override
    public void doStarportToStarportLaunch(obj_id player, obj_id ship, obj_id[] guests, String planet,
        String point) throws InterruptedException
    {
        decline(player, "Use a public starport for travel to another ground terminal.");
    }

    @Override
    public void doHyperspaceSelector(obj_id self, obj_id player) throws InterruptedException
    {
        decline(player, "Choose your ship at the guild bay to launch.");
    }

    @Override
    public int chooseHyperspaceSpot(obj_id self, dictionary data) throws InterruptedException
    {
        return SCRIPT_CONTINUE;
    }
}
