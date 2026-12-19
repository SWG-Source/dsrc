package script.library;

import script.obj_id;

public class spring_fever extends script.base_script
{
    private static boolean active()
    {
        return utils.checkConfigFlag("GameServer", "superFanSpringFever");
    }

    // Round up each currency independently without multiplying large prices.
    private static int salePrice(int cost)
    {
        return cost > 0 ? cost - cost / 4 : cost;
    }

    public static int dutyPartPrice(int cost)
    {
        return active() ? salePrice(cost) : cost;
    }

    // Sale previews are in a class container inside the vendor inventory.
    // Read the current setting at purchase time, even for existing previews.
    private static boolean participating(obj_id preview) throws InterruptedException
    {
        if (!active())
        {
            return false;
        }
        obj_id merchant = getContainedBy(getContainedBy(getContainedBy(preview)));
        String key = "item.vendor.vendor_table";
        if (!isIdValid(merchant) || !hasObjVar(merchant, key))
        {
            return false;
        }
        String table = getStringObjVar(merchant, key);
        return "chronicle_reward_items".equals(table) || "heroic_class_items_1".equals(table)
                || "echo_base_rebel_items".equals(table) || "echo_base_imperial_items".equals(table)
                || "gcw_rebel_recruiter_vendor".equals(table) || "gcw_imperial_recruiter_vendor".equals(table)
                || "rebel_pvp_bf_rewards".equals(table) || "imperial_pvp_bf_rewards".equals(table)
                || "wod_ns_vendor".equals(table) || "wod_sm_vendor".equals(table)
                || "nova_schematic_vendor".equals(table) || "orion_schematic_vendor".equals(table)
                || "mtp_meatlump_vendor".equals(table) || "mtp_corellia_times_vendor".equals(table);
    }

    public static int resourceCost(obj_id preview) throws InterruptedException
    {
        int cost = getIntObjVar(preview, "item.object_for_sale.resource_cost");
        return participating(preview) ? salePrice(cost) : cost;
    }

    public static int[] tokenCosts(obj_id preview) throws InterruptedException
    {
        int[] costs = getIntArrayObjVar(preview, "item.object_for_sale.token_cost");
        if (costs != null && participating(preview))
        {
            costs = costs.clone();
            for (int i = 0; i < costs.length; ++i)
            {
                costs[i] = salePrice(costs[i]);
            }
        }
        return costs;
    }
}
