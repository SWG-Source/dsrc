package script.theme_park.gating.jabba;

import script.obj_id;

public class throne_block extends script.base_script
{
    public throne_block()
    {
    }
    public int OnAboutToReceiveItem(obj_id self, obj_id destinationCell, obj_id transferrer, obj_id item) throws InterruptedException
    {
        return SCRIPT_CONTINUE;
    }
}
