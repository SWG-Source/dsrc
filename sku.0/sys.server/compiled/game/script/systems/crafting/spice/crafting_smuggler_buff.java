package script.systems.crafting.spice;

import script.draft_schematic;
import script.modifiable_int;
import script.obj_id;

public class crafting_smuggler_buff extends crafting_spice
{
    @Override
    public int OnManufacturingSchematicCreation(obj_id self, obj_id player, obj_id prototype,
            draft_schematic schematic, modifiable_int assemblyResult, modifiable_int experimentPoints) throws InterruptedException
    {
        int result = super.OnManufacturingSchematicCreation(self, player, prototype, schematic, assemblyResult, experimentPoints);
        // The shared draft has fixed attributes. The normal crafting path awards at least one experiment point.
        experimentPoints.set(0);
        return result;
    }
}
