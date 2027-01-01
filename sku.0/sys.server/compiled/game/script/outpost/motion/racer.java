package script.outpost.motion;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.callable;
import script.library.outpost_motion_drive;
import script.library.outpost_motion_drive.Power;
import script.library.outpost_release.Entry;

/** Commission and request boost on the persistent datapad device. Its
 * ephemeral mount independently watches the driver's live enrollment. */
public final class racer extends hover_control
{
    private static final String COMMISSION = "outpost.motion.commissionM409";
    private static final String ISSUED = "outpost.motion.commissionedM409";
    private static final int LEFT = menu_info_types.SERVER_MENU35;
    private static final int RIGHT = menu_info_types.SERVER_MENU36;
    private static final int END = menu_info_types.SERVER_MENU37;
    protected String feature() { return "M409"; }

    public int OnAttach(obj_id self) throws InterruptedException
    {
        retire(self);
        if (!hasObjVar(self,COMMISSION)) return SCRIPT_CONTINUE;
        try
        {
            Entry e = active(self,feature());
            check(e != null && e.id.equals(getStringObjVar(self,COMMISSION)) && isObjectPersisted(self),
                "Commission the signed persistent control device only");
            if (hasObjVar(self,ISSUED))
            {
                check(e.id.equals(getStringObjVar(self,ISSUED)),"Reconcile the previous engine journal");
                removeObjVar(self,COMMISSION);
                return SCRIPT_CONTINUE;
            }
            obj_id mount = callable.getCDCallable(self);
            check(isIdValid(mount) && self.equals(callable.getCallableCD(mount)) &&
                eligible(e,mount,getMaster(mount),true) && read(mount) == null,
                "Prepare both idle racing hosts before commissioning");
            // Spend the explicit one-time receipt before initialization.
            // An interrupted write requires reconciliation, never a reset.
            check(setObjVar(self,ISSUED,e.id) && e.id.equals(getStringObjVar(self,ISSUED)),
                "Could not record engine commissioning");
            removeObjVar(self,COMMISSION);
            check(!hasObjVar(self,COMMISSION),"Could not consume commissioning receipt");
            outpost_motion_drive.commissionEngines(e.id,self,mount);
        }
        catch (RuntimeException ex) { held(self,feature(),ex); }
        return SCRIPT_CONTINUE;
    }

    protected void sample(Entry e, Drive d)
    {
        // A lost VCD or an undelivered deadline must not leave an orphaned
        // adjustment. The four check intervals are delivery grace only.
        check(System.currentTimeMillis() - d.next <= 1000L,"Racing deadline was not delivered");
    }

    private static void schedulePower(Drive d)
    {
        if (d.next == Long.MAX_VALUE) return;
        dictionary data = d.message();
        data.put("due",Long.toString(d.next));
        float delay = Math.max(0L,d.next - System.currentTimeMillis()) / 1000.0f;
        check(messageTo(d.owner,"outpostRaceTransition",data,delay,false),"Could not schedule the engine transition");
    }

    private static int thrust(int stock, int permille)
    {
        return (int)((long)stock * permille / 1000L);
    }

    // Advance any previous trip first. A rig that cannot represent idle
    // and single-engine thrust must never accept a new heating demand.
    private static void prepare(Drive d) throws InterruptedException
    {
        Power idle = outpost_motion_drive.boost(d.id,d.owner,d.mount,d.driver,0,0);
        int base = idle.unboostedPermille, single = base + (1000-base)/2;
        int a = thrust(d.first,base), b = thrust(d.second,base);
        d.checkFloor(a,b);
        check(thrust(d.first,single) > a || thrust(d.second,single) > b,
            "This rig cannot resolve individual engine contributions");
    }

    private static void power(Drive d, int request) throws InterruptedException
    {
        d.verify();
        Power p = outpost_motion_drive.boost(d.id,d.owner,d.mount,d.driver,
            (request & 1) == 0 ? 0 : 1000, (request & 2) == 0 ? 0 : 1000);
        int accepted = (p.leftBoost > 0 ? 1 : 0) | (p.rightBoost > 0 ? 2 : 0);
        // Both engines together can reach the existing native acceleration.
        // Each engine contributes one half of the reserved headroom.
        int base = p.unboostedPermille;
        int setting = Math.min(p.powerCeiling,base + (1000-base)*(p.leftBoost+p.rightBoost)/2000);
        long previous = d.next;
        d.apply(thrust(d.first,setting),thrust(d.second,setting),accepted,p.nextChangeMillis);
        if (d.next != previous) schedulePower(d);
        sendDirtyObjectMenuNotification(d.owner);
        if (p.remainingMillis > 0)
            tell(d.driver,"Both engines cut out. Boost returns in " + ((p.remainingMillis + 999L)/1000L) + " s.");
        else
            tell(d.driver,accepted == 0 ? "Race drive ready. Both boosts off." :
                accepted == 3 ? "Both boosts on." : accepted == 1 ? "Left boost on." : "Right boost on.");
    }

    public int outpostRaceTransition(obj_id self, dictionary data) throws InterruptedException
    {
        if (data == null) return SCRIPT_CONTINUE;
        Drive d = null;
        boolean release = false;
        try
        {
            obj_id mount = callable.getCDCallable(self);
            if (!isIdValid(mount) || !mount.equals(data.getObjId("mount"))) return SCRIPT_CONTINUE;
            d = read(mount);
            if (d == null || !self.equals(d.owner) || !feature().equals(d.feature) ||
                !d.token.equals(data.getString("drive")) || !Long.toString(d.next).equals(data.getString("due")))
                return SCRIPT_CONTINUE;
            release = true;
            Entry e = active(self,feature());
            check(d.current(e) && eligible(e,mount,d.driver,false),"Racing enrollment changed");
            if (System.currentTimeMillis() < d.next) schedulePower(d);
            else power(d,0);
            release = false;
        }
        catch (RuntimeException ex) { held(self,feature(),ex); }
        finally
        {
            if (release)
            {
                d.release();
                tell(d.driver,"Race drive ended. Check the device and vehicle before starting again.");
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try
        {
            if (!isObjectPersisted(self)) return SCRIPT_CONTINUE;
            Entry e = active(self,feature());
            obj_id mount = callable.getCDCallable(self);
            if (!eligible(e,mount,player,false) || !self.equals(callable.getCallableCD(mount)) ||
                !hasObjVar(self,"outpost.extensions." + e.value("scope") + ".motion")) return SCRIPT_CONTINUE;
            Drive d = read(mount);
            if (d != null && (!d.current(e) || !player.equals(d.driver) || !self.equals(d.owner)))
                return SCRIPT_CONTINUE;
            rememberDrive(self,player,mount,d);
            if (d != null && d.mode == 0 && d.next != Long.MAX_VALUE)
                offerMenu(e,self,player,menu,LEFT,"Check engine cutout");
            else
            {
                offerMenu(e,self,player,menu,LEFT,d == null ? "Race drive · Start left boost" :
                    (d.mode & 1) != 0 ? "Turn off left boost" : "Turn on left boost");
                offerMenu(e,self,player,menu,RIGHT,d == null ? "Race drive · Start right boost" :
                    (d.mode & 2) != 0 ? "Turn off right boost" : "Turn on right boost");
            }
            if (d != null) offerMenu(e,self,player,menu,END,"End race drive");
        }
        catch (RuntimeException ex) { held(self,feature(),ex); }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if ((item != LEFT && item != RIGHT && item != END) || !isObjectPersisted(self)) return SCRIPT_CONTINUE;
        Drive d = null;
        boolean release = false;
        try
        {
            Entry e = active(self,feature());
            if (e == null || !chose(e,self,player,item)) return SCRIPT_CONTINUE;
            obj_id mount = callable.getCDCallable(self);
            check(eligible(e,mount,player,false) && self.equals(callable.getCallableCD(mount)),
                "Use the current racing device and driver");
            d = read(mount);
            checkDrive(self,player,mount,d);
            check(d == null || (d.current(e) && player.equals(d.driver) && self.equals(d.owner)),
                "Another drive is active");
            if (item == END)
            {
                if (d != null)
                {
                    release = true;
                    outpost_motion_drive.boost(e.id,self,mount,player,0,0);
                    tell(player,"Race drive ended.");
                }
                return SCRIPT_CONTINUE;
            }
            boolean starting = d == null;
            if (starting) d = begin(e,mount,player);
            release = true;
            if (starting) prepare(d);
            power(d,d.mode == 0 && d.next != Long.MAX_VALUE ? 0 : d.mode ^ (item == LEFT ? 1 : 2));
            release = false;
        }
        catch (RuntimeException ex)
        {
            held(self,feature(),ex);
            tell(player,"Race drive unavailable. Check the current driver and commissioned device.");
        }
        finally { if (release) d.release(); }
        return SCRIPT_CONTINUE;
    }
}
