package script.outpost.world;

import script.obj_id;
import script.library.outpost_geography_ecology;
import script.library.outpost_geography_ecology.FordSample;

/** Native crossing measurements on explicitly enrolled players only.
 * The engine retains control of swimming, animation and movement. */
public class geography_ford extends script.base_script
{
    private static final String KEY="outpost.geography.ford";

    private static int observe(obj_id self, boolean entering) throws InterruptedException
    {
        if (!isIdValid(self) || !self.isAuthoritative() || self.isBeingDestroyed() ||
            !hasObjVar(self,KEY) || !isPlayer(self) || !isPlayerConnected(self))
            return SCRIPT_CONTINUE;
        String id=getStringObjVar(self,KEY);
        if (id==null || id.isEmpty()) return SCRIPT_CONTINUE;
        try
        {
            FordSample reading=outpost_geography_ecology.inspectFord(id,self);
            if (reading==null) return SCRIPT_CONTINUE;
            String event=entering?"Swimming started":"Swimming ended";
            int threshold=entering?reading.enterCm:reading.leaveCm;
            boolean inRange=entering ? reading.depthCm>=threshold : reading.depthCm<=threshold;
            String result;
            if (!reading.levelMatches)
                result="The native water surface or bed needs review.";
            else if (reading.swimming!=entering)
                result="The movement state has yet to confirm this transition.";
            else if (!inRange)
                result="This transition is outside the approved depth band.";
            else
                result="The native depth is within the approved band.";
            sendSystemMessage(self,event+" at a depth of "+reading.depthCm+" cm. The approved "
                +(entering?"entry minimum":"exit maximum")+" is "+threshold+" cm. "+result,null);
        }
        catch (IllegalArgumentException unavailable)
        {
            CustomerServiceLog("outpost-geography","Ford observation skipped. Check the enrolled player and active crossing policy.");
        }
        return SCRIPT_CONTINUE;
    }

    public int OnEnterSwimming(obj_id self) throws InterruptedException
    {
        return observe(self,true);
    }

    public int OnExitSwimming(obj_id self) throws InterruptedException
    {
        return observe(self,false);
    }
}
