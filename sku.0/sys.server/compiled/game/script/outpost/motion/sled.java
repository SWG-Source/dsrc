package script.outpost.motion;

import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_motion_drive;
import script.library.outpost_release.Entry;

/** Only adjusts the low- and high-speed steering endpoints. The stock
 * dismount command cannot commit a specific checked position. */
public final class sled extends hover_control
{
    private static final int STEER = menu_info_types.SERVER_MENU35;
    private static final int RELEASE = menu_info_types.SERVER_MENU36;
    protected String feature() { return "M405"; }

    public int OnAttach(obj_id self) throws InterruptedException { return retire(self); }

    protected void sample(Entry e, Drive d) throws InterruptedException
    {
        outpost_motion_drive.Support s = outpost_motion_drive.shoreline(e.id,d.mount);
        check(!s.hold,"The bow, stern or center has no verified support");
        int degrees = (int)Math.floor(s.turnDegreesPerSecond);
        if (d.mode == 0)
        {
            int maximum = Math.max(d.first,d.second);
            int land = Math.min(maximum,(int)Math.floor(s.landDegreesPerSecond));
            int water = Math.min(maximum,(int)Math.floor(s.waterDegreesPerSecond));
            check(land != water,"Land and water need distinct native limits");
            int floor = Math.min(land,water);
            d.checkFloor(Math.min(d.first,floor),Math.min(d.second,floor));
        }
        int mode = s.water ? 2 : 1;
        boolean changed = mode != d.mode;
        d.apply(Math.min(d.first,degrees),Math.min(d.second,degrees),mode,Long.MAX_VALUE);
        if (changed)
            tell(d.driver,(s.water ? "Water" : "Land") + " steering. Vehicle setting up to " +
                Math.min(degrees,Math.max(d.first,d.second)) + " degrees per second.");
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try
        {
            Entry e = active(self,feature());
            if (!eligible(e,self,player,false)) return SCRIPT_CONTINUE;
            Drive d = read(self);
            rememberDrive(self,player,self,d);
            if (d == null)
                offerMenu(e,self,player,menu,STEER,"Start shoreline steering");
            else if (d.current(e) && d.driver.equals(player))
                offerMenu(e,self,player,menu,RELEASE,"End shoreline steering");
        }
        catch (RuntimeException ex) { held(self,feature(),ex); }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != STEER && item != RELEASE) return SCRIPT_CONTINUE;
        Drive d = null;
        boolean release = false;
        try
        {
            Entry e = active(self,feature());
            if (e == null || !chose(e,self,player,item)) return SCRIPT_CONTINUE;
            d = read(self);
            checkDrive(self,player,self,d);
            if (item == RELEASE)
            {
                if (d != null && d.current(e) && d.driver.equals(player))
                {
                    d.release();
                    tell(player,"Shoreline steering ended.");
                }
                return SCRIPT_CONTINUE;
            }
            check(d == null && eligible(e,self,player,false),"The original driver and mount are required");
            d = begin(e,self,player);
            release = true;
            sample(e,d);
            sendDirtyObjectMenuNotification(self);
            release = false;
        }
        catch (RuntimeException ex)
        {
            held(self,feature(),ex);
            tell(player,"Shoreline steering unavailable. Check the mount and surface.");
        }
        finally { if (release) d.release(); }
        return SCRIPT_CONTINUE;
    }
}
