package script.object;

import script.*;
import script.library.utils;

public class sign extends script.base_script
{
    public sign()
    {
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        return initializeCityName(self);
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        return initializeCityName(self);
    }
    private int initializeCityName(obj_id self) throws InterruptedException
    {
        region rgnTest = getSmallestVisibleRegionAtPoint(getLocation(self));
        if (rgnTest == null)
        {
            // spawn_tangible links the sign to its spawner after createObject returns.
            messageTo(self, "setSpawnCityName", null, 5, false);
            return SCRIPT_OVERRIDE;
        }
        String strTest = rgnTest.getName();
        string_id city = utils.unpackString(strTest);
        if (city == null)
        {
            setObjVar(self, "city", "none");
            return SCRIPT_CONTINUE;
        }
        utils.setScriptVar(self, "cityName", strTest);
        messageTo(self, "setCityName", null, 5, false);
        return SCRIPT_CONTINUE;
    }
    public int setSpawnCityName(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id spawner = getObjIdObjVar(self, "spawn.spawner");
        if (isValidId(spawner) && hasObjVar(spawner, "spawn.cityName"))
        {
            string_id city = utils.unpackString(getStringObjVar(spawner, "spawn.cityName"));
            if (city != null)
            {
                setName(self, city);
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int setCityName(obj_id self, dictionary params) throws InterruptedException
    {
        if (!utils.hasScriptVar(self, "cityName"))
        {
            return SCRIPT_CONTINUE;
        }
        String cityName = utils.getStringScriptVar(self, "cityName");
        string_id city = utils.unpackString(cityName);
        if (city == null)
        {
            setObjVar(self, "city", "none");
            return SCRIPT_CONTINUE;
        }
        if (!setName(self, cityName))
        {
        }
        return SCRIPT_CONTINUE;
    }
}
