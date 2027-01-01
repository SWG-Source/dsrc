package script.outpost.systems;

import script.dictionary;
import script.obj_id;
import script.library.outpost_social_expedition;

/** Both the sender and recipient opt into campsite sharing on their own character. */
public final class social_camp extends outpost_social_expedition
{
    private static void failed(obj_id player) throws InterruptedException
    {
        closeViews(player, CAMP);
        tell(player, "Reopen your campsite controls. Check your group, active camp and datapad.");
    }

    public int outpostOpenCamp(obj_id self, dictionary data) throws InterruptedException
    {
        try { campMenu(self, data); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException denied) { failed(self); }
        return SCRIPT_CONTINUE;
    }

    public int outpostCampAnswer(obj_id self, dictionary data) throws InterruptedException
    {
        try { campResponse(self, data); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException denied) { failed(self); }
        return SCRIPT_CONTINUE;
    }

    public int outpostCampTransfer(obj_id self, dictionary data) throws InterruptedException
    {
        try { transferCamp(self, data); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { /* no receipt */ }
        return SCRIPT_CONTINUE;
    }

    public int outpostCampSweep(obj_id self, dictionary data) throws InterruptedException
    {
        try { sweepCamp(self, data); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { closeViews(self, CAMP); }
        return SCRIPT_CONTINUE;
    }

    private static int refresh(obj_id self, boolean leaving) throws InterruptedException
    {
        try
        {
            if (leaving) endCamp(self);
            else beginCamp(self);
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { closeViews(self, CAMP); }
        return SCRIPT_CONTINUE;
    }

    public int OnGroupMembersChanged(obj_id self, obj_id group, obj_id[] members, obj_id[] added, obj_id[] removed)
        throws InterruptedException
    {
        try { changedGroup(self, group, removed); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { closeViews(self, CAMP); }
        return SCRIPT_CONTINUE;
    }

    public int OnAttach(obj_id self) throws InterruptedException { return refresh(self, false); }
    public int OnInitialize(obj_id self) throws InterruptedException { return refresh(self, false); }
    public int OnAddedToWorld(obj_id self) throws InterruptedException { return refresh(self, false); }
    public int OnLogin(obj_id self) throws InterruptedException { return refresh(self, false); }
    public int OnLogout(obj_id self) throws InterruptedException { return refresh(self, true); }
    public int OnDetach(obj_id self) throws InterruptedException { return refresh(self, true); }
    public int OnAddedToGroup(obj_id self, obj_id group) throws InterruptedException { return refresh(self, false); }
    public int OnRemovedFromGroup(obj_id self, obj_id group) throws InterruptedException { return refresh(self, true); }
    public int OnGroupDisbanded(obj_id self, obj_id group) throws InterruptedException { return refresh(self, true); }
}
