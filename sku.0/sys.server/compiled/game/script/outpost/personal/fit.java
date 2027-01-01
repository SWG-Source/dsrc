package script.outpost.personal;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_extension;
import script.library.outpost_personal_fit;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.utils;

/** Explicit enrollment on actor and wearable. The inventory radial requests
 * a comparison on the authoritative player. Neither OK nor a timeout equips. */
public final class fit extends outpost_systems_menu
{
    private static final int MENU=menu_info_types.SERVER_MENU26;
    private static final String SELECTOR="outpost.personal.fit";
    private static final String RELAY="outpost.fitSelection";
    private static final String REQUEST="outpost.fitRequestSerial";
    private static final String CHANGED="The comparison expired or your equipment changed. Select Compare again.";

    private static Entry enrollment(obj_id item) throws InterruptedException
    {
        if (!isIdValid(item) || isPlayer(item) || !hasObjVar(item,SELECTOR)) return null;
        Entry rule=outpost_extension.require(getStringObjVar(item,SELECTOR),"M095");
        outpost_extension.authorize(rule,item);
        return rule;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id actor, menu_info menu) throws InterruptedException
    {
        if (isPlayer(self)) return SCRIPT_CONTINUE;
        try
        {
            Entry rule=enrollment(self);
            if (rule!=null)
            {
                String slot=outpost_personal_fit.comparisonSlot(rule.id,self,actor);
                offerMenu(rule,self,actor,menu,MENU,"Compare in "+slot.replace('_',' '));
            }
        }
        catch (IllegalArgumentException | ArithmeticException unavailable) { /* No unsupported offer. */ }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id actor, int item) throws InterruptedException
    {
        if (item!=MENU || isPlayer(self)) return SCRIPT_CONTINUE;
        try
        {
            Entry rule=enrollment(self);
            if (!chose(rule,self,actor,item)) return SCRIPT_CONTINUE;
            outpost_personal_fit.comparisonSlot(rule.id,self,actor);
            // A relay number orders native menu selections only. It can never
            // serve as evidence of a complete equipment observation.
            long serial=utils.hasScriptVar(actor,REQUEST)?utils.getLongScriptVar(actor,REQUEST):0;
            if (serial<0 || serial==Long.MAX_VALUE || !utils.setScriptVar(actor,REQUEST,serial+1))
                throw new IllegalArgumentException("Comparison selection unavailable");
            String selection=rule.fingerprint+":"+actor.getValue()+":"+self.getValue()+":"+(serial+1);
            dictionary data=new dictionary();
            data.put("item",self);
            data.put("selection",selection);
            if (!utils.setScriptVar(actor,RELAY,selection) || !messageTo(actor,"outpostFitRequested",data,0.0f,false))
            {
                utils.removeScriptVar(actor,RELAY);
                tell(actor,"The comparison could not be opened.");
            }
        }
        catch (IllegalArgumentException | ArithmeticException unavailable) { tell(actor,CHANGED); }
        return SCRIPT_CONTINUE;
    }

    public int outpostFitRequested(obj_id self, dictionary data) throws InterruptedException
    {
        if (!isPlayer(self) || data==null || !data.isObjId("item") || !hasObjVar(self,SELECTOR)
            || !utils.hasScriptVar(self,RELAY) || !utils.hasScriptVar(self,REQUEST)) return SCRIPT_CONTINUE;
        try
        {
            Entry rule=outpost_extension.require(getStringObjVar(self,SELECTOR),"M095");
            outpost_extension.authorize(rule,self);
            obj_id item=data.getObjId("item");
            if (!isIdValid(item)) return SCRIPT_CONTINUE;
            String expected=rule.fingerprint+":"+self.getValue()+":"+item.getValue()+":"+utils.getLongScriptVar(self,REQUEST);
            if (!expected.equals(data.getString("selection")) || !expected.equals(utils.getStringScriptVar(self,RELAY))
                || !utils.removeScriptVar(self,RELAY)) return SCRIPT_CONTINUE;
            outpost_personal_fit.compare(rule.id,self,item);
        }
        catch (IllegalArgumentException | ArithmeticException unavailable) { tell(self,CHANGED); }
        return SCRIPT_CONTINUE;
    }

    public int outpostFitChoice(obj_id self, dictionary response) throws InterruptedException
    {
        if (!isPlayer(self)) return SCRIPT_CONTINUE;
        try
        {
            if (!hasObjVar(self,SELECTOR)) return reset(self,false);
            outpost_personal_fit.review(getStringObjVar(self,SELECTOR),self,response);
        }
        catch (IllegalArgumentException | ArithmeticException unavailable)
        {
            reset(self,false);
            tell(self,CHANGED);
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostFitExpiry(obj_id self, dictionary data) throws InterruptedException
    {
        String ticket=data==null?null:data.getString("ticket");
        if (ticket!=null && isPlayer(self) && outpost_personal_fit.endComparison(self,ticket)) tell(self,CHANGED);
        return SCRIPT_CONTINUE;
    }

    private static int reset(obj_id self, boolean report) throws InterruptedException
    {
        if (isPlayer(self)) utils.removeScriptVar(self,RELAY);
        if (outpost_personal_fit.endComparison(self,null) && report) tell(self,CHANGED);
        return SCRIPT_CONTINUE;
    }

    // These notifications close a visible panel promptly. Correctness also
    // requires both native permits on OK, even if no notification arrived.
    public int OnSkillModsChanged(obj_id self, String[] names, int[] deltas) throws InterruptedException
    {
        return reset(self,true);
    }
    public int OnSkillGranted(obj_id self, String skill) throws InterruptedException { return reset(self,true); }
    public int OnSkillRevoked(obj_id self, String skill) throws InterruptedException { return reset(self,true); }
    public int OnSkillModDone(obj_id self, String name, boolean dead) throws InterruptedException
    {
        return reset(self,!dead);
    }
    public int OnSkillTemplateChanged(obj_id self, String name, boolean state) throws InterruptedException
    {
        return reset(self,true);
    }
    public int OnWorkingSkillChanged(obj_id self, String name, boolean state) throws InterruptedException
    {
        return reset(self,true);
    }
    public int OnLostItem(obj_id self, obj_id destination, obj_id transferer, obj_id item) throws InterruptedException
    {
        return reset(self,true);
    }
    public int OnReceivedItem(obj_id self, obj_id source, obj_id transferer, obj_id item) throws InterruptedException
    {
        return reset(self,true);
    }
    public int OnTransferred(obj_id self, obj_id source, obj_id destination, obj_id transferer) throws InterruptedException
    {
        return reset(self,true);
    }
    public int OnIncapacitated(obj_id self, obj_id source) throws InterruptedException { return reset(self,false); }
    public int OnInitialize(obj_id self) throws InterruptedException { return reset(self,false); }
    public int OnLogin(obj_id self) throws InterruptedException { return reset(self,false); }
    public int OnLogout(obj_id self) throws InterruptedException { return reset(self,false); }
    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException { return reset(self,false); }
    public int OnDetach(obj_id self) throws InterruptedException { return reset(self,false); }
}
