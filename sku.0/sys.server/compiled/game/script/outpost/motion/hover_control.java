package script.outpost.motion;

import java.util.Arrays;
import script.custom_var;
import script.dictionary;
import script.obj_id;
import script.ranged_int_custom_var;
import script.library.battlefield;
import script.library.callable;
import script.library.outpost_extension;
import script.library.outpost_release.Entry;
import script.library.utils;
import script.library.vehicle;

/** An exclusive, reversible adjustment to one spawned hover mount. The
 * persistent control device never stores or inherits movement settings. */
public abstract class hover_control extends motion_gate
{
    private static final String TRIM = "outpost.motion.hoverTrim";
    private static final String OFFER = "outpost.motion.driveOffer";
    protected abstract String feature();

    protected static void check(boolean valid, String reason)
    {
        if (!valid) throw new IllegalStateException(reason);
    }

    private static boolean local(obj_id target)
    {
        return isIdValid(target) && target.isLoaded() && target.isAuthoritative()
            && !target.isBeingDestroyed() && exists(target);
    }

    private static boolean selected(obj_id host, Entry e) throws InterruptedException
    {
        String feature = e.value("feature");
        String binding = "outpost.extensions." + e.value("scope");
        String scriptName = "M405".equals(feature) ? "outpost.motion.sled" : "outpost.motion.racer";
        return hasScript(host,scriptName) &&
            e.id.equals(getStringObjVar(host,"outpost.motion." + feature)) &&
            e.id.equals(getStringObjVar(host,binding + ".entry")) &&
            e.fingerprint.equals(getStringObjVar(host,binding + ".pin"));
    }

    private static boolean compatible(obj_id target, Entry spec)
    {
        String slot = "outpost.travel.vehicle";
        return (!hasObjVar(target,slot) && !hasObjVar(target,slot + "Pin")) ||
            (spec.id.equals(getStringObjVar(target,slot)) && spec.fingerprint.equals(getStringObjVar(target,slot + "Pin")));
    }

    /** Match the current datapad, physical mount, native rider and signed
     * selectors. A freshly called replacement never inherits a session. */
    protected static boolean eligible(Entry e, obj_id mount, obj_id driver, boolean commissioning)
        throws InterruptedException
    {
        if (e == null || !local(mount) || isObjectPersisted(mount) || !isInWorld(mount) ||
            isSpaceScene() || !vehicle.isVehicle(mount) || !vehicle.isDriveableVehicle(mount) ||
            vehicle.isBattlefieldVehicle(mount) || vehicle.isJetPackVehicle(mount) ||
            hasObjVar(mount,battlefield.VAR_CONSTRUCTED) || isDisabled(mount) || isDead(mount) ||
            !selected(mount,e) || !local(driver) || !isPlayer(driver) || !isPlayerActive(driver) ||
            !isPlayerConnected(driver) || !isInWorld(driver) || isDead(driver) || isIncapacitated(driver) ||
            !driver.equals(getMaster(mount)) || !getMountsEnabled() ||
            (isIdValid(getOwner(mount)) && !driver.equals(getOwner(mount))))
            return false;
        if (commissioning ? isIdValid(getRiderId(mount)) :
            !driver.equals(getRiderId(mount)) || !mount.equals(getMountId(driver)) ||
                !driver.equals(getObjectInSlot(mount,"rider")))
            return false;
        Entry spec = outpost_extension.binding(e);
        obj_id cd = callable.getCallableCD(mount), pad = utils.getPlayerDatapad(driver);
        return local(cd) && isObjectPersisted(cd) && local(pad) && driver.equals(getContainedBy(pad)) &&
            pad.equals(getContainedBy(cd)) && !isInSecureTrade(cd) && !isInSecureTrade(mount) &&
            (!isIdValid(getOwner(cd)) || driver.equals(getOwner(cd))) && !hasObjVar(cd,"pet.uses_left") &&
            mount.equals(callable.getCDCallable(cd)) &&
            mount.equals(callable.getCallable(driver,callable.CALLABLE_TYPE_RIDEABLE)) &&
            spec.value("vehicle").equals(getTemplateName(mount)) &&
            spec.value("vehicle").equals(vehicle.getVehicleTemplate(cd)) &&
            compatible(mount,spec) && compatible(cd,spec) &&
            (!"M409".equals(e.value("feature")) || selected(cd,e));
    }

    private static ranged_int_custom_var endpoint(obj_id mount, String feature, int index)
    {
        int start = "M405".equals(feature) ? vehicle.VAR_TURN_RATE_MIN : vehicle.VAR_ACCEL_MIN;
        custom_var v = getCustomVarByName(mount,vehicle.s_varInfoNames[start + index]);
        check(v instanceof ranged_int_custom_var,"No native hover movement setting");
        return (ranged_int_custom_var)v;
    }

    private static int number(String field)
    {
        int n = Integer.parseInt(field);
        check(n >= 0,"Invalid hover movement record");
        return n;
    }

    protected static final class Drive
    {
        final obj_id mount, driver, owner;
        final String feature, id, pin, token;
        final int first, second;
        private int low, high, previousLow, previousHigh;
        int mode;
        long next;

        private Drive(Entry e, obj_id mount, obj_id driver)
        {
            this.mount = mount;
            this.driver = driver;
            owner = getSelf();
            feature = e.value("feature");
            id = e.id;
            pin = e.fingerprint;
            token = Long.toString(System.nanoTime());
            first = low = previousLow = endpoint(mount,feature,0).getValue();
            second = high = previousHigh = endpoint(mount,feature,1).getValue();
            check(first > 0 && second > 0,"Missing positive native hover settings");
            mode = 0;
            next = Long.MAX_VALUE;
        }

        private Drive(obj_id mount, String[] row)
        {
            check(row != null && row.length == 15 && ("M405".equals(row[0]) || "M409".equals(row[0])) &&
                Long.toString(mount.getValue()).equals(row[14]),"Unrecognized hover adjustment");
            this.mount = mount;
            feature = row[0];
            id = row[1];
            pin = row[2];
            token = row[3];
            owner = obj_id.getObjId(Long.parseLong(row[4]));
            driver = obj_id.getObjId(Long.parseLong(row[5]));
            first = number(row[6]);
            second = number(row[7]);
            low = number(row[8]);
            high = number(row[9]);
            previousLow = number(row[10]);
            previousHigh = number(row[11]);
            mode = number(row[12]);
            next = Long.parseLong(row[13]);
            check(first > 0 && second > 0 && low <= first && high <= second &&
                previousLow <= first && previousHigh <= second && mode <= 3 && next > 0 &&
                isIdValid(owner) && isIdValid(driver),"Invalid hover adjustment");
        }

        boolean current(Entry e)
        {
            return e != null && id.equals(e.id) && pin.equals(e.fingerprint);
        }

        private void save()
        {
            String[] row = {feature,id,pin,token,Long.toString(owner.getValue()),Long.toString(driver.getValue()),
                Integer.toString(first),Integer.toString(second),Integer.toString(low),Integer.toString(high),
                Integer.toString(previousLow),Integer.toString(previousHigh),
                Integer.toString(mode),Long.toString(next),Long.toString(mount.getValue())};
            check(setObjVar(mount,TRIM,row) && Arrays.equals(row,getStringArrayObjVar(mount,TRIM)),
                "Could not journal hover adjustment");
        }

        dictionary message()
        {
            dictionary data = new dictionary();
            data.put("mount",mount);
            data.put("drive",token);
            return data;
        }

        void verify()
        {
            check(previousLow == low && previousHigh == high &&
                endpoint(mount,feature,0).getValue() == low && endpoint(mount,feature,1).getValue() == high,
                "Another service changed the hover settings");
        }

        void checkFloor(int a, int b)
        {
            check(a > 0 && b > 0 && a >= endpoint(mount,feature,0).getMinRangeInclusive() &&
                b >= endpoint(mount,feature,1).getMinRangeInclusive(),
                "This profile cannot be represented by the native movement fields");
        }

        // Journal both sides before touching either field. If the second
        // write fails, cleanup recognizes the partial result as well.
        void apply(int a, int b, int state, long deadline)
        {
            verify();
            ranged_int_custom_var x = endpoint(mount,feature,0), y = endpoint(mount,feature,1);
            check(a >= x.getMinRangeInclusive() && b >= y.getMinRangeInclusive() &&
                a >= 0 && b >= 0 && a <= first && b <= second, "Requested limit exceeds native range");
            if (low == a && high == b && mode == state && next == deadline) return;
            low = a;
            high = b;
            mode = state;
            next = deadline;
            save();
            if (previousLow != a) x.setValue(a);
            if (previousHigh != b) y.setValue(b);
            check(x.getValue() == a && y.getValue() == b,"Native hover adjustment rejected");
            if (previousLow != a || previousHigh != b)
            {
                previousLow = a;
                previousHigh = b;
                save();
            }
        }

        private boolean restoreField(int index, int original, int applied, int previous)
        {
            try
            {
                ranged_int_custom_var v = endpoint(mount,feature,index);
                int value = v.getValue();
                // Never overwrite an independent setting that arrived later.
                if (value == original || (value != applied && value != previous)) return true;
                v.setValue(original);
                return v.getValue() == original;
            }
            catch (RuntimeException unavailable)
            {
                // Still attempt the other endpoint. Preserve the journal.
                return false;
            }
        }

        void release()
        {
            if (!isIdValid(mount) || !mount.isAuthoritative() || !hasObjVar(mount,TRIM)) return;
            Drive saved = read(mount);
            if (saved == null || !saved.token.equals(token)) return;
            boolean a = saved.restoreField(0,saved.first,saved.low,saved.previousLow);
            boolean b = saved.restoreField(1,saved.second,saved.high,saved.previousHigh);
            check(a && b,"Native hover restoration requires reconciliation");
            removeObjVar(mount,TRIM);
            check(!hasObjVar(mount,TRIM),"Could not retire restored hover adjustment");
            if (local(owner)) sendDirtyObjectMenuNotification(owner);
        }
    }

    protected static Drive read(obj_id mount)
    {
        return isIdValid(mount) && hasObjVar(mount,TRIM) ? new Drive(mount,getStringArrayObjVar(mount,TRIM)) : null;
    }

    // The ordinary menu receipt seals entry and host. On a VCD the
    // called vehicle and the engine state can both change independently.
    private static String view(obj_id player, obj_id mount, Drive d)
    {
        return player.getValue() + "/" + mount.getValue() + "/" +
            (d == null ? "-" : "M405".equals(d.feature) ? d.token : d.token + "/" + d.mode + "/" + d.next);
    }

    protected static void rememberDrive(obj_id host, obj_id player, obj_id mount, Drive d)
        throws InterruptedException
    {
        check(utils.setScriptVar(host,OFFER,view(player,mount,d)),"Cannot remember the displayed controls");
    }

    protected static void checkDrive(obj_id host, obj_id player, obj_id mount, Drive d)
        throws InterruptedException
    {
        check(utils.hasScriptVar(host,OFFER) && view(player,mount,d).equals(utils.getStringScriptVar(host,OFFER))
            && utils.removeScriptVar(host,OFFER),"The displayed vehicle controls have changed");
    }

    private static void schedule(Drive d)
    {
        check(messageTo(d.mount,"outpostHoverCheck",d.message(),0.25f,false),
            "Could not monitor the active hover mount");
    }

    protected static Drive begin(Entry e, obj_id mount, obj_id driver)
    {
        check(!hasObjVar(mount,TRIM),"Another adjustment is active");
        Drive d = new Drive(e,mount,driver);
        boolean armed = false;
        try
        {
            d.save();
            schedule(d);
            armed = true;
            return d;
        }
        finally { if (!armed) d.release(); }
    }

    // The mount watches its own settings, including when a VCD has gone
    // away and can no longer deliver its next power transition.
    protected abstract void sample(Entry e, Drive d) throws InterruptedException;

    public int outpostHoverCheck(obj_id self, dictionary data) throws InterruptedException
    {
        Drive d = null;
        boolean release = false;
        try
        {
            d = read(self);
            if (data == null || d == null || !feature().equals(d.feature) || !d.token.equals(data.getString("drive")))
                return SCRIPT_CONTINUE;
            release = true;
            Entry e = active(self,feature());
            check(d.current(e) && eligible(e,self,d.driver,false) &&
                d.owner.equals("M405".equals(d.feature) ? self : callable.getCallableCD(self)),
                "Driver or vehicle enrollment changed");
            d.verify();
            sample(e,d);
            schedule(d);
            release = false;
        }
        catch (RuntimeException ex)
        {
            held(self,feature(),ex);
        }
        finally
        {
            if (release)
            {
                d.release();
                tell(d.driver,"Hover control ended. Check the vehicle and driver before starting again.");
            }
        }
        return SCRIPT_CONTINUE;
    }

    protected final int retire(obj_id self) throws InterruptedException
    {
        try
        {
            obj_id mount = hasObjVar(self,TRIM) ? self :
                "M409".equals(feature()) ? callable.getCDCallable(self) : null;
            Drive d = read(mount);
            if (d != null && feature().equals(d.feature) && (self.equals(d.mount) || self.equals(d.owner)))
                d.release();
        }
        catch (RuntimeException ex)
        {
            held(self,feature(),ex);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnLostItem(obj_id self, obj_id destination, obj_id transferer, obj_id item) throws InterruptedException
    {
        Drive d = read(self);
        return d != null && d.driver.equals(item) ? retire(self) : SCRIPT_CONTINUE;
    }
    public int OnInitialize(obj_id self) throws InterruptedException { return retire(self); }
    public int OnMadeAuthoritative(obj_id self) throws InterruptedException { return retire(self); }
    public int OnObjectDisabled(obj_id self, obj_id killer) throws InterruptedException { return retire(self); }
    public int OnRemovingFromWorld(obj_id self) throws InterruptedException { return retire(self); }
    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException { return retire(self); }
    public int OnDestroy(obj_id self) throws InterruptedException { return retire(self); }
    public int OnDetach(obj_id self) throws InterruptedException { return retire(self); }
}
