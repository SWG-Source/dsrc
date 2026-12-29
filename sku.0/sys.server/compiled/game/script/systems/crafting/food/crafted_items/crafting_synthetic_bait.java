package script.systems.crafting.food.crafted_items;

import script.draft_schematic;
import script.obj_id;

public class crafting_synthetic_bait extends crafting_food_organic_water_chef
{
    @Override
    public void calcAndSetPrototypeProperties(obj_id prototype, draft_schematic.attribute[] itemAttributes) throws InterruptedException
    {
        // Apply the draft's fixed complexity and XP without adding food or stomach effects.
        for (draft_schematic.attribute attribute : itemAttributes)
        {
            calcAndSetPrototypeProperty(prototype, attribute);
        }
        setCount(prototype, 5);
    }
}
