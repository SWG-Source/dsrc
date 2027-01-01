package script.outpost.world;

import script.obj_id;
import script.library.outpost_geography_travel;
import script.library.outpost_geography_travel.Address;
import script.library.outpost_geography_travel.Transfer;

/** An enrolled character can see their pending crossing on a real login.
 * Only native transport may settle it or change the character's location. */
public class return_tracker extends script.base_script
{
    private static void pending(obj_id self, boolean lift) throws InterruptedException
    {
        String key=lift?"outpost.geography.lift":"outpost.geography.moon";
        if (!hasObjVar(self,key)) return;
        try
        {
            String id=getStringObjVar(self,key);
            if (id==null || id.isEmpty()) return;
            Transfer record=lift ? outpost_geography_travel.recoverLift(id,self)
                : outpost_geography_travel.recoverMoon(id,self);
            if (record==null || "returned".equals(record.stage) || "arrived".equals(record.stage)) return;
            Address stop=record.lastConfirmed;
            String name=stop.name.replace('_',' ').replace('-',' ');
            String scene=stop.scene.replace('_',' ');
            String kind=lift?"lift crossing":"flight";
            sendSystemMessage(self,"Your "+kind+" is still pending. Your last confirmed landing was "+name
                +" on "+scene+" ("+Math.round(stop.xCm/100.0)+", "+Math.round(stop.zCm/100.0)+").",null);
        }
        catch (IllegalArgumentException unavailable)
        {
            sendSystemMessage(self,"Your "+(lift?"lift":"flight")
                +" record needs review. Contact the operator before booking another trip.",null);
        }
    }

    public int OnLogin(obj_id self) throws InterruptedException
    {
        if (isIdValid(self) && isPlayer(self) && self.isAuthoritative() && isPlayerConnected(self)
            && hasScript(self,"outpost.world.return_tracker"))
        {
            pending(self,false);
            pending(self,true);
        }
        return SCRIPT_CONTINUE;
    }
}
