package script.outpost.motion;

import java.util.ArrayList;
import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_extension;
import script.library.outpost_motion_crew;
import script.library.outpost_release.Entry;
import script.library.outpost_world;
import script.library.sui;
import script.library.utils;

/** The skiff owns the current page, selected bench and both actors.
 * No seat or passenger ID from a client response selects the mount. */
public final class skiff extends motion_gate
{
    private static final int OFFER = menu_info_types.SERVER_MENU40;
    private static final int CLOSE = menu_info_types.SERVER_MENU41;
    private static final String INVITE = "outpost.motion.skiffInvite";

    private static boolean owner(obj_id self, obj_id player)
    {
        return isIdValid(player) && player.equals(getMaster(self))
            && (player.equals(getRiderId(self)) || atConsole(player, self));
    }

    private static boolean grouped(obj_id driver, obj_id guest)
    {
        obj_id group = getGroupObject(driver);
        return isIdValid(group) && isIdValid(guest) && !guest.equals(driver)
            && group.equals(getGroupObject(guest));
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try
        {
            Entry e = active(self, "M403");
            if (e != null && owner(self, player))
            {
                if (outpost_motion_crew.nextBench(e.id, self, player) != null)
                    offerMenu(e, self, player, menu, OFFER, "Invite a passenger");
                offerMenu(e, self, player, menu, CLOSE, "Close boarding and store skiff");
            }
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M403", failure);
        }
        return SCRIPT_CONTINUE;
    }

    private static void roster(Entry e, obj_id self, obj_id driver) throws InterruptedException
    {
        String seat = outpost_motion_crew.nextBench(e.id, self, driver);
        ArrayList<String> names = new ArrayList<String>();
        ArrayList<String> ids = new ArrayList<String>();
        obj_id group = getGroupObject(driver);
        obj_id[] players = isIdValid(group) ? getGroupMemberIds(group) : null;
        if (players != null && seat != null)
            for (obj_id guest : players)
                if (isIdValid(guest) && grouped(driver, guest) && atConsole(guest, self)
                    && outpost_world.canRide(outpost_extension.binding(e).id, self, guest, seat))
                {
                    names.add(getPlayerName(guest));
                    ids.add(Long.toString(guest.getValue()));
                }
        if (ids.isEmpty())
        {
            tell(driver, "No available bench or eligible group member nearby.");
            return;
        }
        int page = sui.listbox(self, driver, "Choose a nearby group member for the next bench.",
            sui.OK_CANCEL, "Skiff passengers", names.toArray(new String[0]), "outpostSkiffChoice");
        remember(e, self, driver, page, "offer", seat + "/" + String.join(",", ids));
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != OFFER && item != CLOSE)
            return SCRIPT_CONTINUE;
        try
        {
            Entry e = active(self, "M403");
            if (e == null || !owner(self, player) || !chose(e, self, player, item))
                return SCRIPT_CONTINUE;
            if (item == OFFER)
                roster(e, self, player);
            else
            {
                int page = sui.msgbox(self, player, "Cancel invitations, safely dismount the crew and request storage?",
                    sui.OK_CANCEL, "Close boarding", "outpostSkiffChoice");
                remember(e, self, player, page, "store", "");
            }
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M403", failure);
            tell(player, "The skiff could not confirm the current crew.");
        }
        return SCRIPT_CONTINUE;
    }

    private static void offer(Entry e, obj_id self, obj_id driver, String context, int index)
        throws InterruptedException
    {
        String[] list = context.split("/", -1);
        if (list.length != 2)
            return;
        String[] ids = list[1].split(",");
        if (index < 0 || index >= ids.length)
            return;
        String seat = list[0];
        obj_id guest = obj_id.getObjId(Long.parseLong(ids[index]));
        long expires = !grouped(driver, guest) || !atConsole(guest, self) ? 0
            : outpost_motion_crew.invite(e.id, self, driver, guest, seat);
        if (expires == 0)
        {
            tell(driver, "The passenger or seat changed. Choose again.");
            return;
        }
        int page = sui.msgbox(self, guest, "Take a bench on " + getPlayerName(driver) + "’s skiff?",
            sui.OK_CANCEL, "Skiff invitation", "outpostSkiffReply");
        if (page < 0 || !utils.setScriptVar(self, INVITE, new String[] { e.id, e.fingerprint,
            Integer.toString(page), ids[index], Long.toString(driver.getValue()), seat, Long.toString(expires) }))
        {
            if (page >= 0)
                forceCloseSUIPage(page);
            outpost_motion_crew.decline(e.id, self, guest, seat, expires);
            tell(driver, "The passenger could not receive this invitation.");
        }
    }

    public int outpostSkiffChoice(obj_id self, dictionary data) throws InterruptedException
    {
        obj_id driver = data == null ? null : data.getObjId("player");
        try
        {
            Entry e = active(self, "M403");
            if (e == null || !owner(self, driver))
                return SCRIPT_CONTINUE;
            Decision choice = accepted(driver, data);
            if (choice == null || !choice.matches(e, self))
                return SCRIPT_CONTINUE;
            if ("offer".equals(choice.action))
                offer(e, self, driver, choice.context, sui.getListboxSelectedRow(data));
            else if ("store".equals(choice.action))
            {
                boolean requested = outpost_motion_crew.storeNearby(e.id, self, driver);
                tell(driver, requested ? "All riders are off. Storage requested."
                    : "Storage is pending. Check the control device, exits and riders, then retry.");
            }
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M403", failure);
            tell(driver, "The skiff needs a fresh crew check.");
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostSkiffReply(obj_id self, dictionary data) throws InterruptedException
    {
        if (data == null || !data.isObjId("player") || !data.isInt("pageId") || !utils.hasScriptVar(self, INVITE))
            return SCRIPT_CONTINUE;
        obj_id guest = data.getObjId("player");
        try
        {
            Entry e = active(self, "M403");
            String[] receipt = utils.getStringArrayScriptVar(self, INVITE);
            if (e == null || receipt == null || receipt.length != 7 || !e.id.equals(receipt[0])
                || !e.fingerprint.equals(receipt[1]) || !receipt[2].equals(Integer.toString(data.getInt("pageId")))
                || !isIdValid(guest) || !guest.equals(sui.getPlayerId(data))
                || !receipt[3].equals(Long.toString(guest.getValue())) || !utils.removeScriptVar(self, INVITE))
                return SCRIPT_CONTINUE;
            obj_id driver = obj_id.getObjId(Long.parseLong(receipt[4]));
            String seat = receipt[5];
            long expires = Long.parseLong(receipt[6]);
            if (sui.getIntButtonPressed(data) != sui.BP_OK || !owner(self, driver)
                || !grouped(driver, guest) || !atConsole(guest, self))
            {
                outpost_motion_crew.decline(e.id, self, guest, seat, expires);
                tell(driver, "The invitation closed without boarding.");
            }
            else if (outpost_motion_crew.accept(e.id, self, driver, guest, seat, expires))
            {
                tell(guest, "Your bench is confirmed.");
                tell(driver, getPlayerName(guest) + " is seated.");
            }
            else
            {
                outpost_motion_crew.decline(e.id, self, guest, seat, expires);
                tell(guest, "The bench could not be confirmed. Check with the driver.");
            }
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M403", failure);
            tell(guest, "Boarding is on hold. Check with the driver.");
        }
        return SCRIPT_CONTINUE;
    }
}
