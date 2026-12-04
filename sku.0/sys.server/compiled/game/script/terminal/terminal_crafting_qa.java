package script.terminal;

import script.*;
import script.library.*;

public class terminal_crafting_qa extends script.base_script
{
    public static final String SCRIPT_VAR = "crafting_qa_frog";
    public static final String CRAFTING_QA_BAG_OBJVAR = "crafting_qa.bag";
    public static final String CRAFTING_QA_ITEM_OBJVAR = "crafting_qa.item";
    public static final String CRAFTING_QA_COOLDOWN = SCRIPT_VAR + ".issueCooldown";
    public static final int BEST_RESOURCE_AMOUNT = 100000;
    public static final int CRAFTING_QA_RESOURCE_AMOUNT = 50000;
    public static final int CRAFTING_QA_RESOURCE_QUALITY = 1000;
    public static final float CRAFTING_QA_MAX_QUALITY_PERCENT = 100.0f;
    public static final String SYNTHETIC_CLOTH_SCHEMATIC = "object/draft_schematic/clothing/component/clothing_synthetic_cloth.iff";
    public static final String COMPONENT_DISPENSER_OBJVAR = "crafting_qa.componentDispenser";
    public static final String COMPONENT_DISPENSER_NO_FACTORY_OBJVAR = "crafting_qa.noFactory";
    public static final int COMPONENT_DISPENSER_CAPACITY = 500;

    public static final String[] COMPONENT_DISPENSER_CATEGORIES =
    {
        "Domestic Trader",
        "Structures Trader",
        "Engineering Trader"
    };

    public static final String[] DOMESTIC_COMPONENT_CATEGORIES =
    {
        "Clothing",
        "Food"
    };

    public static final String[] STRUCTURES_COMPONENT_CATEGORIES =
    {
        "Structures"
    };

    public static final String[] ENGINEERING_COMPONENT_CATEGORIES =
    {
        "Electronic Components"
    };

    public static final String[] FOOD_COMPONENT_CATEGORIES =
    {
        "Food Components",
        "Tissue Culture"
    };

    public static final String[] CLOTHING_COMPONENT_OPTIONS =
    {
        "Armor Padding Dispenser (500 identical components)",
        "Cargo Pocket Dispenser (500 identical components)",
        "Fiberplast Panel Dispenser (500 identical components)",
        "Jewelry Setting Dispenser (500 identical components)",
        "Metal Fasteners Dispenser (500 identical components)",
        "Reinforced Fiberplast Panel Dispenser (500 identical components)",
        "Shoe Sole Dispenser (500 identical components)",
        "Synthetic Cloth Dispenser (500 identical components)",
        "Trim Dispenser (500 identical components)"
    };

    public static final String[] CLOTHING_COMPONENT_PRODUCTS =
    {
        "Armor Padding", "Cargo Pocket", "Fiberplast Panel", "Jewelry Setting", "Metal Fasteners",
        "Reinforced Fiberplast Panel", "Shoe Sole", "Synthetic Cloth", "Trim"
    };

    public static final String[] CLOTHING_COMPONENT_SCHEMATICS =
    {
        "object/draft_schematic/clothing/component/clothing_padding_segment.iff",
        "object/draft_schematic/clothing/component/clothing_cargo_pocket.iff",
        "object/draft_schematic/clothing/component/clothing_fiberplast_panel.iff",
        "object/draft_schematic/clothing/component/clothing_jewelry_setting.iff",
        "object/draft_schematic/clothing/component/clothing_metal_fasteners.iff",
        "object/draft_schematic/clothing/component/clothing_reinforced_fiber_panels.iff",
        "object/draft_schematic/clothing/component/clothing_shoe_sole.iff",
        "object/draft_schematic/clothing/component/clothing_synthetic_cloth.iff",
        "object/draft_schematic/clothing/component/clothing_trim.iff"
    };

    public static final String[] CLOTHING_COMPONENT_TEMPLATES =
    {
        "object/factory/crafting_qa_dispenser_armor_padding.iff",
        "object/factory/crafting_qa_dispenser_cargo_pocket.iff",
        "object/factory/crafting_qa_dispenser_fiberplast_panel.iff",
        "object/factory/crafting_qa_dispenser_jewelry_setting.iff",
        "object/factory/crafting_qa_dispenser_metal_fasteners.iff",
        "object/factory/crafting_qa_dispenser_reinforced_fiberplast_panel.iff",
        "object/factory/crafting_qa_dispenser_shoe_sole.iff",
        "object/factory/crafting_qa_dispenser_synthetic_cloth.iff",
        "object/factory/crafting_qa_dispenser_trim.iff"
    };

    public static final String[] FOOD_COMPONENT_OPTIONS =
    {
        "Alcohol Dispenser (500 identical components)",
        "Ball of Dough Dispenser (500 identical components)",
        "Bantha Butter Dispenser (500 identical components)",
        "Carbosyrup Dispenser (500 identical components)",
        "Cask Dispenser (500 identical components)",
        "Cereal Flakes Dispenser (500 identical components)",
        "Fryer Repair Tool Dispenser (500 identical components)",
        "Large Glass Dispenser (500 identical components)",
        "Protato Dispenser (500 identical components)",
        "Small Glass Dispenser (500 identical components)",
        "Soypro Dispenser (500 identical components)",
        "Sweet Cake Mix Dispenser (500 identical components)"
    };

    public static final String[] FOOD_COMPONENT_PRODUCTS =
    {
        "Alcohol", "Ball of Dough", "Bantha Butter", "Carbosyrup", "Cask", "Cereal Flakes",
        "Fryer Repair Tool", "Large Glass", "Protato", "Small Glass", "Soypro", "Sweet Cake Mix"
    };

    public static final String[] FOOD_COMPONENT_SCHEMATICS =
    {
        "object/draft_schematic/food/drink_alcohol.iff",
        "object/draft_schematic/food/component/ingredient_ball_of_dough.iff",
        "object/draft_schematic/food/dessert_bantha_butter.iff",
        "object/draft_schematic/food/component/ingredient_carbosyrup.iff",
        "object/draft_schematic/food/component/container_cask.iff",
        "object/draft_schematic/food/component/ingredient_cereal_flakes.iff",
        "object/draft_schematic/food/component/component_fryer_repair_tool.iff",
        "object/draft_schematic/food/component/container_large_glass.iff",
        "object/draft_schematic/food/dish_protato.iff",
        "object/draft_schematic/food/component/container_small_glass.iff",
        "object/draft_schematic/food/dish_soypro.iff",
        "object/draft_schematic/food/dessert_sweet_cake_mix.iff"
    };

    public static final String[] FOOD_COMPONENT_TEMPLATES =
    {
        "object/factory/crafting_qa_dispenser_alcohol.iff",
        "object/factory/crafting_qa_dispenser_ball_of_dough.iff",
        "object/factory/crafting_qa_dispenser_bantha_butter.iff",
        "object/factory/crafting_qa_dispenser_carbosyrup.iff",
        "object/factory/crafting_qa_dispenser_cask.iff",
        "object/factory/crafting_qa_dispenser_cereal_flakes.iff",
        "object/factory/crafting_qa_dispenser_fryer_repair_tool.iff",
        "object/factory/crafting_qa_dispenser_large_glass.iff",
        "object/factory/crafting_qa_dispenser_protato.iff",
        "object/factory/crafting_qa_dispenser_small_glass.iff",
        "object/factory/crafting_qa_dispenser_soypro.iff",
        "object/factory/crafting_qa_dispenser_sweet_cake_mix.iff"
    };

    public static final String[] TISSUE_COMPONENT_OPTIONS =
    {
        "Broad-Spectrum Nutrients Dispenser (500 identical components)",
        "Edible Nano Constructors Dispenser (500 identical components)",
        "Hyper Yeast Additive Dispenser (500 identical components)",
        "Hyper Yeast Concentrate Dispenser (500 identical components)",
        "Intelligent Nanonutrients Dispenser (500 identical components)",
        "Micronutrient Supplement Dispenser (500 identical components)",
        "Multisaccharide Dimate Dispenser (500 identical components)",
        "Multisaccharide Pentamate Dispenser (500 identical components)",
        "Multisaccharide Tetramate Dispenser (500 identical components)"
    };

    public static final String[] TISSUE_COMPONENT_PRODUCTS =
    {
        "Broad-Spectrum Nutrients", "Edible Nano Constructors", "Hyper Yeast Additive",
        "Hyper Yeast Concentrate", "Intelligent Nanonutrients", "Micronutrient Supplement",
        "Multisaccharide Dimate", "Multisaccharide Pentamate", "Multisaccharide Tetramate"
    };

    public static final String[] TISSUE_COMPONENT_SCHEMATICS =
    {
        "object/draft_schematic/bio_engineer/bio_component/bio_component_food_medium_nutrition.iff",
        "object/draft_schematic/bio_engineer/bio_component/bio_component_food_heavy_quantity.iff",
        "object/draft_schematic/bio_engineer/bio_component/bio_component_food_light_quantity.iff",
        "object/draft_schematic/bio_engineer/bio_component/bio_component_food_medium_quantity.iff",
        "object/draft_schematic/bio_engineer/bio_component/bio_component_food_heavy_nutrition.iff",
        "object/draft_schematic/bio_engineer/bio_component/bio_component_food_light_nutrition.iff",
        "object/draft_schematic/bio_engineer/bio_component/bio_component_food_light_flavor.iff",
        "object/draft_schematic/bio_engineer/bio_component/bio_component_food_heavy_flavor.iff",
        "object/draft_schematic/bio_engineer/bio_component/bio_component_food_medium_flavor.iff"
    };

    public static final String[] TISSUE_COMPONENT_TEMPLATES =
    {
        "object/factory/crafting_qa_dispenser_broad_spectrum_nutrients.iff",
        "object/factory/crafting_qa_dispenser_edible_nano_constructors.iff",
        "object/factory/crafting_qa_dispenser_hyper_yeast_additive.iff",
        "object/factory/crafting_qa_dispenser_hyper_yeast_concentrate.iff",
        "object/factory/crafting_qa_dispenser_intelligent_nanonutrients.iff",
        "object/factory/crafting_qa_dispenser_micronutrient_supplement.iff",
        "object/factory/crafting_qa_dispenser_multisaccharide_dimate.iff",
        "object/factory/crafting_qa_dispenser_multisaccharide_pentamate.iff",
        "object/factory/crafting_qa_dispenser_multisaccharide_tetramate.iff"
    };

    public static final String[] ELECTRONIC_COMPONENT_OPTIONS =
    {
        "Advanced Control Unit Dispenser (500 identical components)",
        "Advanced Micro Sensor Suite Dispenser (500 identical components)",
        "Control Unit Dispenser (500 identical components)",
        "Electronics GP Module Dispenser (500 identical components)",
        "Electronics Memory Module Dispenser (500 identical components)",
        "Energy Distributor Dispenser (500 identical components)",
        "Micro Sensor Suite Dispenser (500 identical components)",
        "Power Conditioner Dispenser (500 identical components)"
    };

    public static final String[] ELECTRONIC_COMPONENT_PRODUCTS =
    {
        "Advanced Control Unit", "Advanced Micro Sensor Suite", "Control Unit", "Electronics GP Module",
        "Electronics Memory Module", "Energy Distributor", "Micro Sensor Suite", "Power Conditioner"
    };

    public static final String[] ELECTRONIC_COMPONENT_SCHEMATICS =
    {
        "object/draft_schematic/item/component/item_electronic_control_unit_advanced.iff",
        "object/draft_schematic/item/component/item_micro_sensor_suite_advanced.iff",
        "object/draft_schematic/item/component/item_electronic_control_unit.iff",
        "object/draft_schematic/item/component/item_electronics_gp_module.iff",
        "object/draft_schematic/item/component/item_electronics_memory_module.iff",
        "object/draft_schematic/item/component/item_electronic_energy_distributor.iff",
        "object/draft_schematic/item/component/item_micro_sensor_suite.iff",
        "object/draft_schematic/item/component/item_electronic_power_conditioner.iff"
    };

    public static final String[] ELECTRONIC_COMPONENT_TEMPLATES =
    {
        "object/factory/crafting_qa_dispenser_advanced_control_unit.iff",
        "object/factory/crafting_qa_dispenser_advanced_micro_sensor_suite.iff",
        "object/factory/crafting_qa_dispenser_control_unit.iff",
        "object/factory/crafting_qa_dispenser_electronics_gp_module.iff",
        "object/factory/crafting_qa_dispenser_electronics_memory_module.iff",
        "object/factory/crafting_qa_dispenser_energy_distributor.iff",
        "object/factory/crafting_qa_dispenser_micro_sensor_suite.iff",
        "object/factory/crafting_qa_dispenser_power_conditioner.iff"
    };

    public static final String[] STRUCTURE_COMPONENT_OPTIONS =
    {
        "Advanced Heavy Harvesting Mechanism Dispenser (500 identical components)",
        "Advanced Ore Mining Unit Dispenser (500 identical components)",
        "Advanced Turbo Fluidic Drilling Pump Unit Dispenser (500 identical components)",
        "Camp Module: Camp Battery Dispenser (500 identical components)",
        "Camp Module: Cloning Tube Dispenser (500 identical components)",
        "Camp Module: Clothing Station Dispenser (500 identical components)",
        "Camp Module: Entertainment Area Dispenser (500 identical components)",
        "Camp Module: Food Station Dispenser (500 identical components)",
        "Camp Module: Imperial Recruiter Dispenser (500 identical components)",
        "Camp Module: Junk Dealer Dispenser (500 identical components)",
        "Camp Module: Rebel Recruiter Dispenser (500 identical components)",
        "Camp Module: Ship Station Dispenser (500 identical components)",
        "Camp Module: Shuttle Beacon Dispenser (500 identical components)",
        "Camp Module: Structure Station Dispenser (500 identical components)",
        "Camp Module: Weapon Station Dispenser (500 identical components)",
        "Fluidic Drilling Pump Unit Dispenser (500 identical components)",
        "Generator Turbine Dispenser (500 identical components)",
        "Harvesting Mechanism Dispenser (500 identical components)",
        "Heavy Harvesting Mechanism Dispenser (500 identical components)",
        "Light Ore Mining Unit Dispenser (500 identical components)",
        "Light Power Core Unit Dispenser (500 identical components)",
        "Manufacturing Mechanism Dispenser (500 identical components)",
        "Ore Mining Unit Dispenser (500 identical components)",
        "Power Core Unit Dispenser (500 identical components)",
        "Small Structure Storage Module Dispenser (500 identical components)",
        "Structural Module Dispenser (500 identical components)",
        "Structure Storage Module Dispenser (500 identical components)",
        "Turbo Fluidic Drilling Pump Unit Dispenser (500 identical components)",
        "Wall Module Dispenser (500 identical components)"
    };

    public static final String[] STRUCTURE_COMPONENT_PRODUCTS =
    {
        "Advanced Heavy Harvesting Mechanism", "Advanced Ore Mining Unit", "Advanced Turbo Fluidic Drilling Pump Unit",
        "Camp Module: Camp Battery", "Camp Module: Cloning Tube", "Camp Module: Clothing Station",
        "Camp Module: Entertainment Area", "Camp Module: Food Station", "Camp Module: Imperial Recruiter",
        "Camp Module: Junk Dealer", "Camp Module: Rebel Recruiter", "Camp Module: Ship Station",
        "Camp Module: Shuttle Beacon", "Camp Module: Structure Station", "Camp Module: Weapon Station",
        "Fluidic Drilling Pump Unit", "Generator Turbine", "Harvesting Mechanism", "Heavy Harvesting Mechanism",
        "Light Ore Mining Unit", "Light Power Core Unit", "Manufacturing Mechanism", "Ore Mining Unit",
        "Power Core Unit", "Small Structure Storage Module", "Structural Module", "Structure Storage Module",
        "Turbo Fluidic Drilling Pump Unit", "Wall Module"
    };

    public static final String[] STRUCTURE_COMPONENT_SCHEMATICS =
    {
        "object/draft_schematic/structure/component/structure_heavy_harvesting_mechanism_advanced.iff",
        "object/draft_schematic/structure/component/structure_ore_mining_unit_advanced.iff",
        "object/draft_schematic/structure/component/structure_turbo_fluidic_drilling_pumping_unit_advanced.iff",
        "object/draft_schematic/camp/modules/battery_module.iff",
        "object/draft_schematic/camp/modules/cloning_tube_module.iff",
        "object/draft_schematic/camp/modules/crafting_clothing_module.iff",
        "object/draft_schematic/camp/modules/entertainment_area_module.iff",
        "object/draft_schematic/camp/modules/crafting_food_module.iff",
        "object/draft_schematic/camp/modules/imperial_recruiter_module.iff",
        "object/draft_schematic/camp/modules/junk_dealer_module.iff",
        "object/draft_schematic/camp/modules/rebel_recruiter_module.iff",
        "object/draft_schematic/camp/modules/crafting_space_module.iff",
        "object/draft_schematic/camp/modules/shuttle_beacon_module.iff",
        "object/draft_schematic/camp/modules/crafting_structure_module.iff",
        "object/draft_schematic/camp/modules/crafting_weapon_module.iff",
        "object/draft_schematic/structure/component/structure_fluidic_drilling_pumping_unit.iff",
        "object/draft_schematic/structure/component/structure_generator_turbine.iff",
        "object/draft_schematic/structure/component/structure_harvesting_mechanism.iff",
        "object/draft_schematic/structure/component/structure_heavy_harvesting_mechanism.iff",
        "object/draft_schematic/structure/component/structure_light_ore_mining_unit.iff",
        "object/draft_schematic/structure/component/structure_light_power_core_unit.iff",
        "object/draft_schematic/structure/component/structure_manufacturing_mechanism.iff",
        "object/draft_schematic/structure/component/structure_ore_mining_unit.iff",
        "object/draft_schematic/structure/component/structure_power_core_unit.iff",
        "object/draft_schematic/structure/component/structure_small_storage_section.iff",
        "object/draft_schematic/structure/component/structural_module.iff",
        "object/draft_schematic/structure/component/structure_storage_section.iff",
        "object/draft_schematic/structure/component/structure_turbo_fluidic_drilling_pumping_unit.iff",
        "object/draft_schematic/structure/component/wall_module.iff"
    };

    public static final String[] STRUCTURE_COMPONENT_TEMPLATES =
    {
        "object/factory/crafting_qa_dispenser_advanced_heavy_harvesting_mechanism.iff",
        "object/factory/crafting_qa_dispenser_advanced_ore_mining_unit.iff",
        "object/factory/crafting_qa_dispenser_advanced_turbo_fluidic_drilling_pump_unit.iff",
        "object/factory/crafting_qa_dispenser_camp_module_camp_battery.iff",
        "object/factory/crafting_qa_dispenser_camp_module_cloning_tube.iff",
        "object/factory/crafting_qa_dispenser_camp_module_clothing_station.iff",
        "object/factory/crafting_qa_dispenser_camp_module_entertainment_area.iff",
        "object/factory/crafting_qa_dispenser_camp_module_food_station.iff",
        "object/factory/crafting_qa_dispenser_camp_module_imperial_recruiter.iff",
        "object/factory/crafting_qa_dispenser_camp_module_junk_dealer.iff",
        "object/factory/crafting_qa_dispenser_camp_module_rebel_recruiter.iff",
        "object/factory/crafting_qa_dispenser_camp_module_ship_station.iff",
        "object/factory/crafting_qa_dispenser_camp_module_shuttle_beacon.iff",
        "object/factory/crafting_qa_dispenser_camp_module_structure_station.iff",
        "object/factory/crafting_qa_dispenser_camp_module_weapon_station.iff",
        "object/factory/crafting_qa_dispenser_fluidic_drilling_pump_unit.iff",
        "object/factory/crafting_qa_dispenser_generator_turbine.iff",
        "object/factory/crafting_qa_dispenser_harvesting_mechanism.iff",
        "object/factory/crafting_qa_dispenser_heavy_harvesting_mechanism.iff",
        "object/factory/crafting_qa_dispenser_light_ore_mining_unit.iff",
        "object/factory/crafting_qa_dispenser_light_power_core_unit.iff",
        "object/factory/crafting_qa_dispenser_manufacturing_mechanism.iff",
        "object/factory/crafting_qa_dispenser_ore_mining_unit.iff",
        "object/factory/crafting_qa_dispenser_power_core_unit.iff",
        "object/factory/crafting_qa_dispenser_small_structure_storage_module.iff",
        "object/factory/crafting_qa_dispenser_structural_module.iff",
        "object/factory/crafting_qa_dispenser_structure_storage_module.iff",
        "object/factory/crafting_qa_dispenser_turbo_fluidic_drilling_pump_unit.iff",
        "object/factory/crafting_qa_dispenser_wall_module.iff"
    };

    public static final String[] INGREDIENT_KIT_OPTIONS =
    {
        "Singing Mountain Clan Mask"
    };

    public static final String[] CRAFTING_EQUIPMENT_OPTIONS =
    {
        "Complete WOD Crafting Kit",
        "Maximum-Quality Crafting Stations & Tools",
        "Five Resource Deeds",
        "Blixtev's Ultra Crafting Suit"
    };

    public static final String[] MAX_QUALITY_CRAFTING_OPTIONS =
    {
        "Complete Set (11 items)",
        "Weapon Crafting Station",
        "Structure Crafting Station",
        "Clothing Crafting Station",
        "Food Crafting Station",
        "Generic Crafting Tool",
        "Weapon Crafting Tool",
        "Structure Crafting Tool",
        "Clothing Crafting Tool",
        "Food Crafting Tool",
        "Ship Crafting Tool",
        "Ship Crafting Station"
    };

    public static final String[] MAX_QUALITY_CRAFTING_SCHEMATICS =
    {
        "object/draft_schematic/item/item_weapon_station.iff",
        "object/draft_schematic/item/item_structure_station.iff",
        "object/draft_schematic/item/item_clothing_station.iff",
        "object/draft_schematic/item/item_food_station.iff",
        "object/draft_schematic/item/item_generic_tool.iff",
        "object/draft_schematic/item/item_weapon_tool.iff",
        "object/draft_schematic/item/item_structure_tool.iff",
        "object/draft_schematic/item/item_clothing_tool.iff",
        "object/draft_schematic/item/item_food_tool.iff",
        "object/draft_schematic/item/item_space_tool.iff",
        "object/draft_schematic/item/item_space_station.iff"
    };

    public static final String[] WOD_CRAFTING_EQUIPMENT_SCHEMATICS =
    {
        "object/draft_schematic/item/item_generic_tool.iff",
        "object/draft_schematic/item/item_clothing_tool.iff",
        "object/draft_schematic/item/item_structure_tool.iff",
        "object/draft_schematic/item/item_clothing_station.iff",
        "object/draft_schematic/item/item_structure_station.iff"
    };

    public static final String[] CRAFTING_QA_OPTIONS =
    {
        "Character Presets",
        "Crafting Equipment",
        "Best Currently Spawned Resources",
        "Exact Maximum Resources",
        "Component Dispensers",
        "Schematic Ingredient Kits",
        "WOD Schematics",
        "WOD Crafting Status",
        "WOD Crafting Warps",
        "Altar Requirements",
        "QA Utilities",
        "Cleanup QA Supplies"
    };

    public static final String[] CRAFTING_PROFESSION_OPTIONS =
    {
        "Level 90 Domestic Trader",
        "Level 90 Structures Trader",
        "Level 90 Munitions Trader",
        "Level 90 Engineering Trader",
        "Level 90 Entertainer"
    };

    public static final String[] CRAFTING_PROFESSION_LABELS =
    {
        "Domestic Trader",
        "Structures Trader",
        "Munitions Trader",
        "Engineering Trader",
        "Entertainer"
    };

    public static final String[] CRAFTING_PROFESSION_TEMPLATES =
    {
        "trader_0a",
        "trader_0b",
        "trader_0c",
        "trader_0d",
        "entertainer_1a"
    };

    public static final String[] QA_UTILITY_OPTIONS =
    {
        "Storage Chests"
    };

    public static final String[] STORAGE_CHEST_OPTIONS =
    {
        "Complete Storage Set (6 chests)",
        "Plain Chest",
        "Cheap Chest",
        "Technical Chest",
        "Elegant Chest",
        "Rustic Chest",
        "Modern Chest"
    };

    public static final String[] STORAGE_CHEST_TEMPLATES =
    {
        "object/tangible/furniture/plain/plain_chest_s01.iff",
        "object/tangible/furniture/cheap/chest_s01.iff",
        "object/tangible/furniture/technical/chest_s01.iff",
        "object/tangible/furniture/elegant/chest_s01.iff",
        "object/tangible/furniture/rustic/chest_rustic_s01.iff",
        "object/tangible/furniture/modern/chest_modern_style_01.iff"
    };

    public static final String[] STORAGE_CHEST_NAMES =
    {
        "QA Storage Chest - Plain",
        "QA Storage Chest - Cheap",
        "QA Storage Chest - Technical",
        "QA Storage Chest - Elegant",
        "QA Storage Chest - Rustic",
        "QA Storage Chest - Modern"
    };

    public static final String[] RESOURCE_CATEGORIES =
    {
        "Asteroid", "Chemical", "Creature Resources", "Energy",
        "Flora Resources", "Gas", "Mineral", "Water"
    };

    public static final String[] RESOURCE_BASE_TYPES =
    {
        "Asteroid", "chemical", "creature_resources", "energy",
        "flora_resources", "gas", "mineral", "water"
    };

    public static final String[] TREE_SCHEMATICS =
    {
        "item_wod_pro_tree_01_schematic", "item_wod_pro_tree_02_schematic",
        "item_wod_pro_tree_03_schematic", "item_wod_pro_tree_04_schematic",
        "item_wod_pro_tree_05_schematic", "item_wod_pro_tree_06_schematic",
        "item_wod_pro_tree_07_schematic", "item_wod_pro_tree_08_schematic",
        "item_wod_pro_tree_09_schematic", "item_wod_pro_tree_10_schematic",
        "item_wod_pro_tree_11_schematic", "item_wod_pro_tree_12_schematic"
    };

    public static final String[] BOSS_REWARDS =
    {
        "item_wod_bossloot_ns_backpack", "item_wod_bossloot_ns_bracer",
        "item_wod_bossloot_smc_backpack", "item_wod_bossloot_smc_bicep_l",
        "item_wod_bossloot_smc_bicep_r", "item_wod_bossloot_smc_bracer_l",
        "item_wod_bossloot_smc_bracer_r"
    };

    public static final String[] NS_CLOTHING_SCHEMATICS =
    {
        "item_wod_ns_boots", "item_wod_ns_shroud", "item_wod_ns_pest_leggings",
        "item_wod_ns_scou_leggings", "item_wod_ns_wrap", "item_wod_ns_mantle",
        "item_wod_ns_havoc", "item_wod_ns_hood", "item_wod_ns_tarn_shroud"
    };

    public static final String[] SMC_CLOTHING_SCHEMATICS =
    {
        "item_wod_smc_boots", "item_wod_smc_wrap", "item_wod_smc_shroud",
        "item_wod_smc_mantle", "item_wod_smc_skirt_1", "item_wod_smc_skirt_2",
        "item_wod_smc_skirt_3", "item_wod_smc_guard", "item_wod_smc_hood",
        "item_schematic_wod_sm_mask_01"
    };

    public static final String[] WOD_STRUCTURE_SCHEMATICS =
    {
        "item_wod_ns_schematic_maiden", "item_wod_ns_schematic_mother",
        "item_wod_ns_schematic_crone", "item_wod_ns_schematic_tower",
        "item_wod_ns_schematic_gate", "item_wod_ns_schematic_hut",
        "item_wod_ns_schematic_fence", "item_wod_smc_schematic_stones",
        "item_wod_smc_schematic_tril", "item_wod_smc_schematic_hut",
        "item_wod_smc_schematic_wall"
    };

    public static final String[] WOD_OTHER_SCHEMATICS =
    {
        "item_wod_ns_schematic_crafting",
        "wod_potted_plant_schem_01", "wod_potted_plant_schem_02",
        "wod_potted_plant_schem_03", "wod_potted_plant_schem_04",
        "wod_potted_plant_schem_05", "wod_potted_plant_schem_06",
        "wod_potted_plant_schem_07", "wod_potted_plant_schem_08",
        "wod_potted_plant_schem_09"
    };

    public int OnAttach(obj_id self) throws InterruptedException
    {
        setName(self, "Crafting QA Frog");
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        setName(self, "Crafting QA Frog");
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (canUse(player))
        {
            mi.addRootMenu(menu_info_types.ITEM_USE, new string_id("", ""));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item == menu_info_types.ITEM_USE && canUse(player))
        {
            showCraftingQaMenu(player);
        }
        return SCRIPT_CONTINUE;
    }

    public boolean canUse(obj_id player) throws InterruptedException
    {
        return isIdValid(player) && isPlayer(player) && isGod(player) && getGodLevel(player) >= 50;
    }

    public boolean canUseCraftingQa(obj_id player) throws InterruptedException
    {
        return canUse(player);
    }

    public String[] getRewardDisplayItems(String[] itemNames) throws InterruptedException
    {
        String[] displayItems = new String[itemNames.length];
        for (int i = 0; i < itemNames.length; i++)
        {
            String localizedName = localize(new string_id("static_item_n", itemNames[i]));
            if (localizedName == null || localizedName.length() == 0)
            {
                localizedName = "[MISSING NAME]";
            }
            displayItems[i] = localizedName + "  { " + itemNames[i] + " }";
        }
        return displayItems;
    }

    public void showCraftingQaMenu(obj_id player) throws InterruptedException
    {
        if (!canUseCraftingQa(player)) return;
        showList(player,
            "Prepare a disposable test character, then perform the real crafting and quest steps. This terminal never creates finished WOD products or advances quests.",
            "Crafting QA", CRAFTING_QA_OPTIONS, "handleCraftingQaMenu");
    }

    public int handleCraftingQaMenu(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, CRAFTING_QA_OPTIONS.length)) return SCRIPT_CONTINUE;
        switch (sui.getListboxSelectedRow(params))
        {
            case 0: showCraftingProfessionMenu(player); break;
            case 1: showCraftingEquipmentMenu(player); break;
            case 2: showBestResourceCategories(player); break;
            case 3: showExactResourceCategories(player); break;
            case 4: showFactoryComponentMenu(player); break;
            case 5: showIngredientKitMenu(player); break;
            case 6: showWodSchematicCategories(player); break;
            case 7: showCraftingQaStatus(player); break;
            case 8: showCraftingQaWarps(player); break;
            case 9: showAltarRequirements(player); break;
            case 10: showQaUtilitiesMenu(player); break;
            case 11: confirmCraftingQaCleanup(player); break;
            default: cleanScriptVars(player); break;
        }
        return SCRIPT_CONTINUE;
    }

    public void showCraftingProfessionMenu(obj_id player) throws InterruptedException
    {
        showList(player,
            "WARNING: A preset replaces the character's current ground profession, level progression, and expertise. Use a disposable test character.",
            "Crafting QA Character Presets", CRAFTING_PROFESSION_OPTIONS, "handleCraftingProfessionSelect");
    }

    public int handleCraftingProfessionSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, CRAFTING_PROFESSION_TEMPLATES.length)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        utils.setScriptVar(player, SCRIPT_VAR + ".craftingProfession", idx);
        sui.msgbox(getSelf(), player,
            "Replace this character's current ground profession with a level 90 " + CRAFTING_PROFESSION_LABELS[idx] + "?\n\nThis cannot restore the previous skill or expertise allocation.",
            sui.YES_NO, "Confirm QA Profession Change", "handleConfirmCraftingProfession");
        return SCRIPT_CONTINUE;
    }

    public int handleConfirmCraftingProfession(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (sui.getIntButtonPressed(params) != sui.BP_OK || !canUseCraftingQa(player))
        {
            showCraftingQaMenu(player);
            return SCRIPT_CONTINUE;
        }
        int idx = utils.getIntScriptVar(player, SCRIPT_VAR + ".craftingProfession");
        if (idx < 0 || idx >= CRAFTING_PROFESSION_TEMPLATES.length) return SCRIPT_CONTINUE;
        String oldTemplate = getSkillTemplate(player);
        revokeGroundProfessionSkills(player);
        int combatXp = getExperiencePoints(player, "combat_general");
        if (combatXp != 0) grantExperiencePoints(player, "combat_general", -combatXp);
        skill.recalcPlayerPools(player, true);
        setSkillTemplate(player, CRAFTING_PROFESSION_TEMPLATES[idx]);
        respec.autoLevelPlayer(player, 90, false);
        utils.fullExpertiseReset(player, true);
        skill.setPlayerStatsForLevel(player, 90);
        expertise.autoAllocateExpertiseByLevel(player, false);
        removeIfPresent(player, "expertise_reset");
        logCraftingQa(player, "Profession preset " + oldTemplate + " -> " + CRAFTING_PROFESSION_TEMPLATES[idx]);
        sendSystemMessageTestingOnly(player, "Crafting QA preset applied: level 90 " + CRAFTING_PROFESSION_LABELS[idx] + ".");
        showCraftingQaMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void revokeGroundProfessionSkills(obj_id player) throws InterruptedException
    {
        String[] skills = getSkillListingForPlayer(player);
        int attempts = skills == null ? 0 : skills.length;
        while (skills != null && skills.length > 0 && attempts-- > 0)
        {
            for (String skillName : skills)
            {
                if (!skillName.startsWith("species_") && !skillName.startsWith("social_language_") &&
                    !skillName.startsWith("utility_") && !skillName.startsWith("common_") &&
                    !skillName.startsWith("demo_") && !skillName.startsWith("force_title_") &&
                    !skillName.startsWith("force_sensitive_") && !skillName.startsWith("pilot_") &&
                    !skillName.startsWith("internal_expertise_") && !skillName.startsWith("class_chronicles_") &&
                    !skillName.startsWith("combat_melee_basic") && !skillName.startsWith("combat_ranged_weapon_basic"))
                {
                    skill.revokeSkillSilent(player, skillName);
                }
            }
            skills = getSkillListingForPlayer(player);
        }
        utils.fullExpertiseReset(player, false);
        skill.recalcPlayerPools(player, true);
    }

    public void showCraftingEquipmentMenu(obj_id player) throws InterruptedException
    {
        showList(player, "Crafted stations and tools are made through their real schematics at 100% quality. Equipment is tagged for QA cleanup and placed directly in character inventory.",
            "Crafting QA Equipment", CRAFTING_EQUIPMENT_OPTIONS, "handleCraftingEquipmentSelect");
    }

    public int handleCraftingEquipmentSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, CRAFTING_EQUIPMENT_OPTIONS.length)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        if (idx == 1)
        {
            showMaxQualityCraftingMenu(player);
            return SCRIPT_CONTINUE;
        }
        if (!beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(inventory))
        {
            sendSystemMessageTestingOnly(player, "Unable to access character inventory.");
            return SCRIPT_CONTINUE;
        }
        int created = 0;
        if (idx == 0)
        {
            created = issueCompleteWodCraftingKit(player, inventory);
            if (created < 0)
            {
                logCraftingQa(player, "Complete WOD crafting kit failed");
                showCraftingEquipmentMenu(player);
                return SCRIPT_CONTINUE;
            }
        }
        else if (idx == 2)
        {
            created = issueResourceDeeds(player, inventory, 5);
            if (created < 0)
            {
                logCraftingQa(player, "Five resource deeds failed");
                showCraftingEquipmentMenu(player);
                return SCRIPT_CONTINUE;
            }
        }
        else
        {
            if (getVolumeFree(inventory) < 1)
            {
                sendSystemMessageTestingOnly(player, "You need one free character inventory slot for Blixtev's Ultra Crafting Suit.");
                showCraftingEquipmentMenu(player);
                return SCRIPT_CONTINUE;
            }
            if (isIdValid(createQaStaticItem("item_god_craftingsuit_06_01", inventory))) created++;
            else
            {
                logCraftingQa(player, "Blixtev's Ultra Crafting Suit failed");
                sendSystemMessageTestingOnly(player, "Unable to create Blixtev's Ultra Crafting Suit.");
                showCraftingEquipmentMenu(player);
                return SCRIPT_CONTINUE;
            }
        }
        logCraftingQa(player, "Issued equipment option " + idx + " created=" + created);
        sendSystemMessageTestingOnly(player, "Created " + created + " Crafting QA supply items.");
        showCraftingEquipmentMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void showMaxQualityCraftingMenu(obj_id player) throws InterruptedException
    {
        if (!canUseCraftingQa(player)) return;
        showList(player,
            "Each item is made through its real draft schematic at 100% quality, placed directly in character inventory, and produces the maximum 15.0 crafting effectiveness.",
            "Maximum-Quality Crafting Equipment", MAX_QUALITY_CRAFTING_OPTIONS, "handleMaxQualityCraftingSelect");
    }

    public int handleMaxQualityCraftingSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, MAX_QUALITY_CRAFTING_OPTIONS.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(inventory))
        {
            sendSystemMessageTestingOnly(player, "Unable to access character inventory.");
            return SCRIPT_CONTINUE;
        }

        int selection = sui.getListboxSelectedRow(params);
        int firstSchematic = selection == 0 ? 0 : selection - 1;
        int itemCount = selection == 0 ? MAX_QUALITY_CRAFTING_SCHEMATICS.length : 1;
        if (getVolumeFree(inventory) < itemCount)
        {
            sendSystemMessageTestingOnly(player, "You need " + itemCount + " free character inventory slot" + (itemCount == 1 ? "" : "s") + " for that crafting equipment selection.");
            showMaxQualityCraftingMenu(player);
            return SCRIPT_CONTINUE;
        }

        obj_id[] createdItems = new obj_id[itemCount];
        int created = 0;
        for (int i = 0; i < itemCount; i++)
        {
            obj_id item = createQaCraftedItem(MAX_QUALITY_CRAFTING_SCHEMATICS[firstSchematic + i], inventory);
            if (!isIdValid(item)) break;
            createdItems[created++] = item;
        }

        if (created != itemCount)
        {
            destroyCreatedQaItems(createdItems, created);
            logCraftingQa(player, "Maximum-quality crafting equipment failed selection=" + selection + " rolledBack=" + created);
            sendSystemMessageTestingOnly(player, "Unable to create the complete crafting equipment selection. No items were issued.");
        }
        else
        {
            logCraftingQa(player, "Issued maximum-quality crafting equipment selection=" + selection + " created=" + created);
            sendSystemMessageTestingOnly(player, "Created " + created + " crafting equipment item" + (created == 1 ? "" : "s") + " at 100% quality (15.0 effectiveness).");
        }
        showMaxQualityCraftingMenu(player);
        return SCRIPT_CONTINUE;
    }

    public int issueCompleteWodCraftingKit(obj_id player, obj_id inventory) throws InterruptedException
    {
        int itemCount = WOD_CRAFTING_EQUIPMENT_SCHEMATICS.length + 6;
        if (getVolumeFree(inventory) < itemCount)
        {
            sendSystemMessageTestingOnly(player, "You need " + itemCount + " free character inventory slots for the complete WOD crafting kit.");
            return -1;
        }

        obj_id[] createdItems = new obj_id[itemCount];
        int created = 0;
        for (String schematic : WOD_CRAFTING_EQUIPMENT_SCHEMATICS)
        {
            obj_id item = createQaCraftedItem(schematic, inventory);
            if (!isIdValid(item))
            {
                destroyCreatedQaItems(createdItems, created);
                sendSystemMessageTestingOnly(player, "Unable to create the complete WOD crafting kit. No items were issued.");
                return -1;
            }
            createdItems[created++] = item;
        }
        obj_id suit = createQaStaticItem("item_god_craftingsuit_06_01", inventory);
        if (!isIdValid(suit))
        {
            destroyCreatedQaItems(createdItems, created);
            sendSystemMessageTestingOnly(player, "Unable to create the complete WOD crafting kit. No items were issued.");
            return -1;
        }
        createdItems[created++] = suit;
        for (int i = 0; i < 5; i++)
        {
            obj_id deed = createQaObject("object/tangible/veteran_reward/resource.iff", inventory);
            if (!isIdValid(deed))
            {
                destroyCreatedQaItems(createdItems, created);
                sendSystemMessageTestingOnly(player, "Unable to create the complete WOD crafting kit. No items were issued.");
                return -1;
            }
            createdItems[created++] = deed;
        }
        return created;
    }

    public int issueResourceDeeds(obj_id player, obj_id inventory, int itemCount) throws InterruptedException
    {
        if (getVolumeFree(inventory) < itemCount)
        {
            sendSystemMessageTestingOnly(player, "You need " + itemCount + " free character inventory slots for the resource deeds.");
            return -1;
        }
        obj_id[] createdItems = new obj_id[itemCount];
        int created = 0;
        for (int i = 0; i < itemCount; i++)
        {
            obj_id deed = createQaObject("object/tangible/veteran_reward/resource.iff", inventory);
            if (!isIdValid(deed))
            {
                destroyCreatedQaItems(createdItems, created);
                sendSystemMessageTestingOnly(player, "Unable to create all resource deeds. No deeds were issued.");
                return -1;
            }
            createdItems[created++] = deed;
        }
        return created;
    }

    public void showQaUtilitiesMenu(obj_id player) throws InterruptedException
    {
        if (!canUseCraftingQa(player)) return;
        showList(player,
            "General-purpose tools for preparing QA characters and test spaces.",
            "Crafting QA Utilities", QA_UTILITY_OPTIONS, "handleQaUtilitySelect");
    }

    public int handleQaUtilitySelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, QA_UTILITY_OPTIONS.length)) return SCRIPT_CONTINUE;
        if (sui.getListboxSelectedRow(params) == 0) showStorageChestMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void showStorageChestMenu(obj_id player) throws InterruptedException
    {
        if (!canUseCraftingQa(player)) return;
        showList(player,
            "Each chest is permanent player furniture with capacity for 50 items. Chests are not removed by Cleanup QA Supplies.",
            "QA Storage Chests", STORAGE_CHEST_OPTIONS, "handleStorageChestSelect");
    }

    public int handleStorageChestSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, STORAGE_CHEST_OPTIONS.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;

        int selection = sui.getListboxSelectedRow(params);
        int firstChest = selection == 0 ? 0 : selection - 1;
        int chestCount = selection == 0 ? STORAGE_CHEST_TEMPLATES.length : 1;
        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(inventory) || getVolumeFree(inventory) < chestCount)
        {
            sendSystemMessageTestingOnly(player, "You need " + chestCount + " free inventory slot" + (chestCount == 1 ? "" : "s") + " for that storage selection.");
            showStorageChestMenu(player);
            return SCRIPT_CONTINUE;
        }

        obj_id[] createdChests = new obj_id[chestCount];
        int created = 0;
        for (int i = 0; i < chestCount; i++)
        {
            int chestIndex = firstChest + i;
            obj_id chest = createObject(STORAGE_CHEST_TEMPLATES[chestIndex], inventory, "");
            if (!isIdValid(chest)) break;
            setName(chest, STORAGE_CHEST_NAMES[chestIndex]);
            createdChests[created++] = chest;
        }

        if (created != chestCount)
        {
            for (int i = 0; i < created; i++)
            {
                if (isIdValid(createdChests[i]) && exists(createdChests[i])) destroyObject(createdChests[i]);
            }
            logCraftingQa(player, "Storage chest issue failed selection=" + selection + " rolledBack=" + created);
            sendSystemMessageTestingOnly(player, "Unable to create the complete storage selection. No chests were issued.");
        }
        else
        {
            logCraftingQa(player, "Issued storage chests selection=" + selection + " created=" + created);
            sendSystemMessageTestingOnly(player, "Created " + created + " permanent QA storage chest" + (created == 1 ? "." : "s."));
        }
        showStorageChestMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void showBestResourceCategories(obj_id player) throws InterruptedException
    {
        showList(player, "Each selection creates one 100,000-unit stack from the best available resource in that class.",
            "Crafting QA Resources", RESOURCE_CATEGORIES, "handleBestResourceCategory");
    }

    public int handleBestResourceCategory(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, RESOURCE_BASE_TYPES.length)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        String[] classes = getResourceChildClasses(RESOURCE_BASE_TYPES[idx]);
        if (classes == null || classes.length == 0) classes = new String[] { RESOURCE_BASE_TYPES[idx] };
        String[] classNames = getResourceClassNames(classes);
        if (classNames == null || classNames.length != classes.length) classNames = classes.clone();
        sortResourceClassesByDisplayName(classes, classNames);
        utils.setBatchScriptVar(player, SCRIPT_VAR + ".resourceClasses", classes);
        showList(player, "Select a resource class. Descendant resource types are included automatically.",
            RESOURCE_CATEGORIES[idx], classNames, "handleBestResourceSelect");
        return SCRIPT_CONTINUE;
    }

    public int handleBestResourceSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        String[] classes = utils.getStringBatchScriptVar(player, SCRIPT_VAR + ".resourceClasses");
        if (classes == null || !validCraftingSelection(player, params, classes.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        String resourceClass = classes[sui.getListboxSelectedRow(params)];
        obj_id[] resourceTypes = craftinglib.getAllResourceChildren(resourceClass);
        obj_id best = resourceTypes == null || resourceTypes.length == 0 ? null : craftinglib.findBestResourceByAverage(resourceTypes);
        obj_id crate = isIdValid(best)
            ? createResourceCrate(best, BEST_RESOURCE_AMOUNT, utils.getInventoryContainer(player))
            : null;
        if (isIdValid(crate))
        {
            setObjVar(crate, CRAFTING_QA_ITEM_OBJVAR, 1);
            logCraftingQa(player, "Issued resource class " + resourceClass + " amount=" + BEST_RESOURCE_AMOUNT);
            sendSystemMessageTestingOnly(player, "Issued 100,000 units of the best available " + resourceClass + ".");
        }
        else
        {
            logCraftingQa(player, "FAILED resource class " + resourceClass);
            sendSystemMessageTestingOnly(player, "Unable to create a resource crate for " + resourceClass + ".");
        }
        showBestResourceCategories(player);
        return SCRIPT_CONTINUE;
    }

    public void showExactResourceCategories(obj_id player) throws InterruptedException
    {
        showList(player,
            "Grants a 50,000-unit QA resource stack directly to inventory for an exact leaf resource class. Every applicable stat is 1000, and these depleted QA types never enter planetary resource pools.",
            "Exact Maximum Resources", RESOURCE_CATEGORIES, "handleExactResourceCategory");
    }

    public int handleExactResourceCategory(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, RESOURCE_BASE_TYPES.length)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        String[] classes = getLeafResourceChildClasses(RESOURCE_BASE_TYPES[idx]);
        if (classes == null || classes.length == 0) classes = new String[] { RESOURCE_BASE_TYPES[idx] };
        String[] classNames = getResourceClassNames(classes);
        if (classNames == null || classNames.length != classes.length) classNames = classes.clone();
        sortResourceClassesByDisplayName(classes, classNames);
        utils.setBatchScriptVar(player, SCRIPT_VAR + ".exactResourceClasses", classes);
        showList(player, "Select the exact resource type. Availability in the live resource cycle is not required.",
            RESOURCE_CATEGORIES[idx] + " - Exact Types", classNames, "handleExactResourceSelect");
        return SCRIPT_CONTINUE;
    }

    public int handleExactResourceSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        String[] classes = utils.getStringBatchScriptVar(player, SCRIPT_VAR + ".exactResourceClasses");
        if (classes == null || !validCraftingSelection(player, params, classes.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        obj_id inventory = utils.getInventoryContainer(player);
        String resourceClass = classes[sui.getListboxSelectedRow(params)];
        obj_id resourceStack = isIdValid(inventory) && getVolumeFree(inventory) >= 1
            ? grantQaResource(resourceClass, CRAFTING_QA_RESOURCE_AMOUNT, CRAFTING_QA_RESOURCE_QUALITY, inventory, player)
            : null;
        if (isIdValid(resourceStack))
        {
            setObjVar(resourceStack, CRAFTING_QA_ITEM_OBJVAR, 1);
            logCraftingQa(player, "Issued exact maximum resource class=" + resourceClass + " amount=" + CRAFTING_QA_RESOURCE_AMOUNT);
            sendSystemMessageTestingOnly(player, "Issued 50,000 units of QA " + resourceClass + " directly to inventory with applicable stats at 1000.");
        }
        else
        {
            logCraftingQa(player, "FAILED exact maximum resource class=" + resourceClass);
            sendSystemMessageTestingOnly(player, "Unable to create exact QA resource " + resourceClass + ". Verify that it is a leaf resource class and that inventory has room.");
        }
        showExactResourceCategories(player);
        return SCRIPT_CONTINUE;
    }

    public void sortResourceClassesByDisplayName(String[] resourceClasses, String[] displayNames)
    {
        if (resourceClasses == null || displayNames == null || resourceClasses.length != displayNames.length) return;
        for (int i = 1; i < displayNames.length; i++)
        {
            String resourceClass = resourceClasses[i];
            String displayName = displayNames[i];
            int j = i - 1;
            while (j >= 0 && compareResourceDisplayRows(displayNames[j], resourceClasses[j], displayName, resourceClass) > 0)
            {
                resourceClasses[j + 1] = resourceClasses[j];
                displayNames[j + 1] = displayNames[j];
                j--;
            }
            resourceClasses[j + 1] = resourceClass;
            displayNames[j + 1] = displayName;
        }
    }

    public int compareResourceDisplayRows(String leftName, String leftClass, String rightName, String rightClass)
    {
        if (leftName == null) leftName = "";
        if (rightName == null) rightName = "";
        int result = leftName.compareToIgnoreCase(rightName);
        if (result != 0) return result;
        result = leftName.compareTo(rightName);
        if (result != 0) return result;
        if (leftClass == null) leftClass = "";
        if (rightClass == null) rightClass = "";
        return leftClass.compareToIgnoreCase(rightClass);
    }

    public void showFactoryComponentMenu(obj_id player) throws InterruptedException
    {
        showList(player,
            "Creates permanent admin-only QA component dispensers. Each dispenser is one unique 500-unit production batch; its 100%-quality output is identical within that batch and prohibited from factory use.",
            "Component Dispensers", COMPONENT_DISPENSER_CATEGORIES, "handleFactoryComponentCategorySelect");
    }

    public int handleFactoryComponentCategorySelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, COMPONENT_DISPENSER_CATEGORIES.length)) return SCRIPT_CONTINUE;
        int selection = sui.getListboxSelectedRow(params);
        showComponentProfessionMenu(player, selection);
        return SCRIPT_CONTINUE;
    }

    public void showComponentProfessionMenu(obj_id player, int profession) throws InterruptedException
    {
        if (profession == 0)
        {
            showList(player, "Select a Domestic Trader component category.", "Domestic Trader Components", DOMESTIC_COMPONENT_CATEGORIES, "handleDomesticComponentCategorySelect");
        }
        else if (profession == 1)
        {
            showList(player, "Select a Structures Trader component category.", "Structures Trader Components", STRUCTURES_COMPONENT_CATEGORIES, "handleStructuresComponentCategorySelect");
        }
        else
        {
            showList(player, "Select an Engineering Trader component category.", "Engineering Trader Components", ENGINEERING_COMPONENT_CATEGORIES, "handleEngineeringComponentCategorySelect");
        }
    }

    public int handleDomesticComponentCategorySelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, DOMESTIC_COMPONENT_CATEGORIES.length)) return SCRIPT_CONTINUE;
        int selection = sui.getListboxSelectedRow(params);
        showComponentProductMenu(player, 0, selection);
        return SCRIPT_CONTINUE;
    }

    public int handleStructuresComponentCategorySelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, STRUCTURES_COMPONENT_CATEGORIES.length)) return SCRIPT_CONTINUE;
        int selection = sui.getListboxSelectedRow(params);
        showComponentProductMenu(player, 1, selection);
        return SCRIPT_CONTINUE;
    }

    public int handleEngineeringComponentCategorySelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, ENGINEERING_COMPONENT_CATEGORIES.length)) return SCRIPT_CONTINUE;
        int selection = sui.getListboxSelectedRow(params);
        showComponentProductMenu(player, 2, selection);
        return SCRIPT_CONTINUE;
    }

    public void showComponentProductMenu(obj_id player, int profession, int category) throws InterruptedException
    {
        if (profession == 0 && category == 0)
        {
            showList(player, "Select a clothing component dispenser.", "Domestic Trader - Clothing", CLOTHING_COMPONENT_OPTIONS, "handleClothingComponentSelect");
        }
        else if (profession == 0 && category == 1)
        {
            showList(player, "Select a Domestic Food component category.", "Domestic Trader - Food", FOOD_COMPONENT_CATEGORIES, "handleFoodComponentCategorySelect");
        }
        else if (profession == 0 && category == 2)
        {
            showList(player, "Select a food component dispenser.", "Domestic Food - Components", FOOD_COMPONENT_OPTIONS, "handleFoodComponentSelect");
        }
        else if (profession == 0)
        {
            showList(player, "Select a tissue culture dispenser.", "Domestic Food - Tissue Culture", TISSUE_COMPONENT_OPTIONS, "handleTissueComponentSelect");
        }
        else if (profession == 1)
        {
            showList(player, "Select a structure component dispenser.", "Structures Trader - Structures", STRUCTURE_COMPONENT_OPTIONS, "handleStructureComponentSelect");
        }
        else
        {
            showList(player, "Select an electronic component dispenser.", "Engineering Trader - Electronic Components", ELECTRONIC_COMPONENT_OPTIONS, "handleElectronicComponentSelect");
        }
    }

    public int handleClothingComponentSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, CLOTHING_COMPONENT_OPTIONS.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        int selection = sui.getListboxSelectedRow(params);
        issueComponentDispenser(player, CLOTHING_COMPONENT_PRODUCTS[selection], CLOTHING_COMPONENT_SCHEMATICS[selection], CLOTHING_COMPONENT_TEMPLATES[selection], 0, 0);
        return SCRIPT_CONTINUE;
    }

    public int handleFoodComponentCategorySelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, FOOD_COMPONENT_CATEGORIES.length)) return SCRIPT_CONTINUE;
        int selection = sui.getListboxSelectedRow(params);
        showComponentProductMenu(player, 0, selection + 2);
        return SCRIPT_CONTINUE;
    }

    public int handleFoodComponentSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, FOOD_COMPONENT_OPTIONS.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        int selection = sui.getListboxSelectedRow(params);
        issueComponentDispenser(player, FOOD_COMPONENT_PRODUCTS[selection], FOOD_COMPONENT_SCHEMATICS[selection], FOOD_COMPONENT_TEMPLATES[selection], 0, 2);
        return SCRIPT_CONTINUE;
    }

    public int handleTissueComponentSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, TISSUE_COMPONENT_OPTIONS.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        int selection = sui.getListboxSelectedRow(params);
        issueComponentDispenser(player, TISSUE_COMPONENT_PRODUCTS[selection], TISSUE_COMPONENT_SCHEMATICS[selection], TISSUE_COMPONENT_TEMPLATES[selection], 0, 3);
        return SCRIPT_CONTINUE;
    }

    public int handleStructureComponentSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, STRUCTURE_COMPONENT_OPTIONS.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        int selection = sui.getListboxSelectedRow(params);
        issueComponentDispenser(player, STRUCTURE_COMPONENT_PRODUCTS[selection], STRUCTURE_COMPONENT_SCHEMATICS[selection], STRUCTURE_COMPONENT_TEMPLATES[selection], 1, 0);
        return SCRIPT_CONTINUE;
    }

    public int handleElectronicComponentSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, ELECTRONIC_COMPONENT_OPTIONS.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        int selection = sui.getListboxSelectedRow(params);
        issueComponentDispenser(player, ELECTRONIC_COMPONENT_PRODUCTS[selection], ELECTRONIC_COMPONENT_SCHEMATICS[selection], ELECTRONIC_COMPONENT_TEMPLATES[selection], 2, 0);
        return SCRIPT_CONTINUE;
    }

    public void issueComponentDispenser(obj_id player, String product, String schematic, String dispenserTemplate, int profession, int category) throws InterruptedException
    {
        obj_id inventory = utils.getInventoryContainer(player);
        int requiredSlots = 1;
        if (!isIdValid(inventory) || getVolumeFree(inventory) < requiredSlots)
        {
            sendSystemMessageTestingOnly(player, "You need " + requiredSlots + " free character inventory slot" + (requiredSlots == 1 ? "." : "s."));
            showComponentProductMenu(player, profession, category);
            return;
        }

        obj_id dispenser = createQaComponentDispenser(schematic, dispenserTemplate, COMPONENT_DISPENSER_CAPACITY, inventory);
        if (isIdValid(dispenser))
        {
            String batchId = getStringObjVar(dispenser, "crafting_qa.batchId");
            setObjVar(dispenser, "crafting_qa.product", product);
            if (getCount(dispenser) == COMPONENT_DISPENSER_CAPACITY)
            {
                logCraftingQa(player, "Issued component dispenser=" + dispenser + " batch=" + batchId + " schematic=" + schematic + " template=" + dispenserTemplate + " count=" + COMPONENT_DISPENSER_CAPACITY);
                sendSystemMessageTestingOnly(player, "Issued a QA " + product + " Dispenser with batch identifier " + batchId + " and 500 identical 100%-quality components.");
            }
            else
            {
                destroyObject(dispenser);
                logCraftingQa(player, "FAILED component dispenser initialization schematic=" + schematic + " template=" + dispenserTemplate);
                sendSystemMessageTestingOnly(player, "Unable to initialize the " + product + " dispenser. No item was issued.");
            }
        }
        else
        {
            logCraftingQa(player, "FAILED component dispenser creation schematic=" + schematic + " template=" + dispenserTemplate);
            sendSystemMessageTestingOnly(player, "Unable to create the " + product + " dispenser. No item was issued.");
        }
        showComponentProductMenu(player, profession, category);
    }

    public void showIngredientKitMenu(obj_id player) throws InterruptedException
    {
        showList(player,
            "Issues exact recipe inputs without creating the finished item. Resource quantities match the schematic, and component requirements are supplied as genuine factory crates.",
            "Schematic Ingredient Kits", INGREDIENT_KIT_OPTIONS, "handleIngredientKitSelect");
    }

    public int handleIngredientKitSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, INGREDIENT_KIT_OPTIONS.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(inventory) || getVolumeFree(inventory) < 5)
        {
            sendSystemMessageTestingOnly(player, "You need five free character inventory slots while the four-part mask kit is assembled.");
            showIngredientKitMenu(player);
            return SCRIPT_CONTINUE;
        }

        obj_id[] issued = new obj_id[4];
        int created = 0;
        issued[created] = grantQaResource("copper_diatium", 40, CRAFTING_QA_RESOURCE_QUALITY, inventory, player);
        if (isIdValid(issued[created])) created++;
        if (created == 1)
        {
            issued[created] = grantQaResource("petrochem_inert_polymer", 10, CRAFTING_QA_RESOURCE_QUALITY, inventory, player);
            if (isIdValid(issued[created])) created++;
        }
        if (created == 2)
        {
            issued[created] = grantQaResource("hide_bristley_dathomir", 30, CRAFTING_QA_RESOURCE_QUALITY, inventory, player);
            if (isIdValid(issued[created])) created++;
        }
        if (created == 3)
        {
            obj_id schematic = createMaximumQualityManufacturingSchematic(SYNTHETIC_CLOTH_SCHEMATIC, inventory);
            if (isIdValid(schematic))
            {
                issued[created] = createFactoryCrate(schematic, 2, inventory);
                destroyObject(schematic);
                if (isIdValid(issued[created])) created++;
            }
        }

        if (created != issued.length)
        {
            destroyCreatedQaItems(issued, created);
            logCraftingQa(player, "SMC Mask ingredient kit FAILED rolledBack=" + created);
            sendSystemMessageTestingOnly(player, "Unable to assemble the complete SMC Mask ingredient kit. All partial supplies were removed.");
        }
        else
        {
            for (obj_id item : issued) setObjVar(item, CRAFTING_QA_ITEM_OBJVAR, 1);
            logCraftingQa(player, "Issued SMC Mask ingredient kit: copper_diatium=40 petrochem_inert_polymer=10 synthetic_cloth=2 hide_bristley_dathomir=30");
            sendSystemMessageTestingOnly(player, "Issued the SMC Mask kit: 40 Ditanium Copper, 10 Polymer, a factory crate of 2 identical Synthetic Cloth, and 30 Dathomirian Bristley Hide.");
        }
        showIngredientKitMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void showWodSchematicCategories(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "Potted Trees", "Nightsister Clothing", "Singing Mountain Clothing",
            "Structures and Decorations", "Boss Rewards", "Additional WOD Schematics"
        };
        showList(player, "These are one-use schematic items. Finished products are never generated.",
            "WOD Crafting Schematics", options, "handleWodSchematicCategory");
    }

    public int handleWodSchematicCategory(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, 6)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        String[] items = getWodCraftingSchematics(idx);
        utils.setScriptVar(player, SCRIPT_VAR + ".craftingSchematicCategory", idx);
        showList(player, "Select one schematic to place directly in character inventory.",
            "WOD Schematics", getRewardDisplayItems(items), "handleWodSchematicSelect");
        return SCRIPT_CONTINUE;
    }

    public int handleWodSchematicSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        int category = utils.getIntScriptVar(player, SCRIPT_VAR + ".craftingSchematicCategory");
        String[] items = getWodCraftingSchematics(category);
        if (!validCraftingSelection(player, params, items.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        String itemName = items[sui.getListboxSelectedRow(params)];
        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(inventory) || getVolumeFree(inventory) < 1)
        {
            logCraftingQa(player, "FAILED WOD schematic " + itemName + " inventory full");
            sendSystemMessageTestingOnly(player, "You need one free character inventory slot for the WOD schematic.");
            showWodSchematicCategories(player);
            return SCRIPT_CONTINUE;
        }

        obj_id item = createQaStaticItem(itemName, inventory);
        if (isIdValid(item))
        {
            logCraftingQa(player, "Issued WOD schematic " + itemName);
            sendSystemMessageTestingOnly(player, "Issued " + itemName + " directly to character inventory.");
        }
        else
        {
            logCraftingQa(player, "FAILED WOD schematic " + itemName);
            sendSystemMessageTestingOnly(player, "FAILED to issue " + itemName + ".");
        }
        showWodSchematicCategories(player);
        return SCRIPT_CONTINUE;
    }

    public String[] getWodCraftingSchematics(int category)
    {
        if (category == 0) return TREE_SCHEMATICS;
        if (category == 1) return NS_CLOTHING_SCHEMATICS;
        if (category == 2) return SMC_CLOTHING_SCHEMATICS;
        if (category == 3) return WOD_STRUCTURE_SCHEMATICS;
        if (category == 4) return BOSS_REWARDS;
        return WOD_OTHER_SCHEMATICS;
    }

    public void showCraftingQaStatus(obj_id player) throws InterruptedException
    {
        String[] repairQuests =
        {
            "wod_ns_repair_alter_01", "wod_ns_repair_alter_02", "wod_ns_repair_alter_03", "wod_ns_repair_alter_04",
            "wod_sm_repair_alter_01", "wod_sm_repair_alter_02", "wod_sm_repair_alter_03", "wod_sm_repair_alter_04"
        };
        String prompt = "Skill template: " + getSkillTemplate(player) + "\n" +
            "Domestic phase 4: " + yesNo(hasSkill(player, "class_domestics_phase4_novice")) + "\n" +
            "Structures phase 4: " + yesNo(hasSkill(player, "class_structures_phase4_novice")) + "\n" +
            "Entertainer phase 4: " + yesNo(hasSkill(player, "class_entertainer_phase4_novice")) + "\n\n";
        for (String quest : repairQuests) prompt += questStatus(player, quest) + " " + quest + "\n";
        prompt += "\nLearned altar schematics:";
        for (int i = 1; i <= 4; i++)
        {
            prompt += "\nAltar " + i + ": " + yesNo(hasSchematic(player, "object/draft_schematic/item/theme_park/wod_crafting_alter_" + i + ".iff"));
        }
        sui.msgbox(getSelf(), player, prompt, sui.OK_ONLY, "Crafting QA Status", "handleReturnToCraftingQa");
    }

    public int handleReturnToCraftingQa(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (canUseCraftingQa(player)) showCraftingQaMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void showCraftingQaWarps(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "Nightsister Sage and Rancor Tamer",
            "Singing Mountain Sage and Rancor Tamer",
            "Altar 1 (-1150, 1281)", "Altar 2 (1455, 1387)",
            "Altar 3 (-6703, 3087)", "Altar 4 (2774, 6466)"
        };
        showList(player, "Warps do not grant or advance quests.", "WOD Crafting Warps", options, "handleCraftingQaWarp");
    }

    public int handleCraftingQaWarp(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, 6)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        float[] x = { -4002, 156, -1150, 1455, -6703, 2774 };
        float[] y = { 0, 430, 128, 135, 125, 15 };
        float[] z = { -58, 4527, 1281, 1387, 3087, 6466 };
        warpPlayer(player, "dathomir", x[idx], y[idx], z[idx], null, 0, 0, 0, "", false);
        logCraftingQa(player, "Warped to WOD crafting destination " + idx);
        return SCRIPT_CONTINUE;
    }

    public void showAltarRequirements(obj_id player) throws InterruptedException
    {
        String prompt = "Craft each key normally after the altar teaches its schematic. The production altar checks rounded crafting-component values:\n\n" +
            "Altar 1: 3 / 3 / 6\n" +
            "Altar 2: 3 / 3 / 3 / 3\n" +
            "Altar 3: 3 / 6 / 3\n" +
            "Altar 4: 6 / 2 / 2 / 2\n\n" +
            "The frog does not create keys or send repair signals.";
        sui.msgbox(getSelf(), player, prompt, sui.OK_ONLY, "WOD Altar Requirements", "handleReturnToCraftingQa");
    }

    public void confirmCraftingQaCleanup(obj_id player) throws InterruptedException
    {
        sui.msgbox(getSelf(), player,
            "Delete all frog-issued objects still tagged as Crafting QA supplies?\n\nCrafted products, learned schematics, resources already consumed, quests, and ordinary items are preserved.",
            sui.YES_NO, "Confirm Crafting QA Cleanup", "handleConfirmCraftingQaCleanup");
    }

    public int handleConfirmCraftingQaCleanup(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (sui.getIntButtonPressed(params) == sui.BP_OK && canUseCraftingQa(player))
        {
            obj_id inventory = utils.getInventoryContainer(player);
            int removed = isIdValid(inventory) ? destroyTaggedQaItems(inventory) : 0;
            removeIfPresent(player, CRAFTING_QA_BAG_OBJVAR);
            logCraftingQa(player, "Cleaned up QA supplies removed=" + removed);
            sendSystemMessageTestingOnly(player, "Removed " + removed + " Crafting QA supply objects.");
        }
        showCraftingQaMenu(player);
        return SCRIPT_CONTINUE;
    }

    public int destroyTaggedQaItems(obj_id container) throws InterruptedException
    {
        int removed = 0;
        obj_id[] contents = getContents(container);
        if (contents == null) return 0;
        for (obj_id item : contents)
        {
            if (!isIdValid(item) || !exists(item)) continue;
            if (hasObjVar(item, CRAFTING_QA_ITEM_OBJVAR) || hasObjVar(item, CRAFTING_QA_BAG_OBJVAR))
            {
                destroyObject(item);
                removed++;
            }
            else
            {
                removed += destroyTaggedQaItems(item);
            }
        }
        return removed;
    }

    public obj_id createQaObject(String template, obj_id destination) throws InterruptedException
    {
        obj_id item = createObject(template, destination, "");
        if (isIdValid(item)) setObjVar(item, CRAFTING_QA_ITEM_OBJVAR, 1);
        return item;
    }

    public obj_id createQaCraftedItem(String draftSchematic, obj_id destination) throws InterruptedException
    {
        obj_id item = makeCraftedItem(draftSchematic, CRAFTING_QA_MAX_QUALITY_PERCENT, destination);
        if (isIdValid(item)) setObjVar(item, CRAFTING_QA_ITEM_OBJVAR, 1);
        return item;
    }

    public obj_id createMaximumQualityManufacturingSchematic(String draftSchematic, obj_id destination) throws InterruptedException
    {
        obj_id schematic = createSchematic(draftSchematic, destination);
        if (!isIdValid(schematic)) return null;

        draft_schematic.attribute[] attributes = getAllSchematicAttributes(schematic);
        if (attributes != null && attributes.length > 0)
        {
            for (draft_schematic.attribute attribute : attributes)
            {
                attribute.resourceMaxValue = attribute.maxValue;
                attribute.currentValue = attribute.maxValue;
            }
            if (!setSchematicAttributes(schematic, attributes))
            {
                destroyObject(schematic);
                return null;
            }
        }

        draft_schematic.attribute[] experimental = getAllSchematicExperimentalAttributes(schematic);
        if (experimental != null && experimental.length > 0)
        {
            for (draft_schematic.attribute attribute : experimental)
            {
                attribute.resourceMaxValue = attribute.maxValue;
                attribute.currentValue = attribute.maxValue;
            }
            if (!setSchematicExperimentalAttributes(schematic, experimental))
            {
                destroyObject(schematic);
                return null;
            }
        }
        return schematic;
    }

    public void destroyCreatedQaItems(obj_id[] items, int count) throws InterruptedException
    {
        if (items == null) return;
        for (int i = 0; i < count && i < items.length; i++)
        {
            if (isIdValid(items[i]) && exists(items[i])) destroyObject(items[i]);
        }
    }

    public obj_id createQaStaticItem(String itemName, obj_id destination) throws InterruptedException
    {
        obj_id item = static_item.createNewItemFunction(itemName, destination);
        if (isIdValid(item)) setObjVar(item, CRAFTING_QA_ITEM_OBJVAR, 1);
        return item;
    }

    public boolean beginCraftingQaIssue(obj_id player) throws InterruptedException
    {
        int now = getGameTime();
        if (utils.hasScriptVar(player, CRAFTING_QA_COOLDOWN) && now - utils.getIntScriptVar(player, CRAFTING_QA_COOLDOWN) < 2)
        {
            sendSystemMessageTestingOnly(player, "Please wait a moment before issuing another QA item.");
            return false;
        }
        utils.setScriptVar(player, CRAFTING_QA_COOLDOWN, now);
        return true;
    }

    public boolean validCraftingSelection(obj_id player, dictionary params, int length) throws InterruptedException
    {
        if (params == null || params.isEmpty() || !canUseCraftingQa(player)) return false;
        if (sui.getIntButtonPressed(params) == sui.BP_CANCEL) return false;
        int idx = sui.getListboxSelectedRow(params);
        return idx >= 0 && idx < length;
    }

    public void logCraftingQa(obj_id player, String action) throws InterruptedException
    {
        CustomerServiceLog("craftingQaFrog", "User: (" + player + ") " + getName(player) + " - " + action);
    }

    public boolean isQuestActive(obj_id player, String quest) throws InterruptedException
    {
        return questIsQuestActive(questGetQuestId("quest/" + quest), player);
    }

    public String questStatus(obj_id player, String quest) throws InterruptedException
    {
        if (isQuestActive(player, quest)) return "[ACTIVE]";
        if (groundquests.hasCompletedQuest(player, quest)) return "[COMPLETE]";
        return "[NOT STARTED]";
    }

    public String yesNo(boolean value)
    {
        return value ? "Yes" : "No";
    }

    public void removeIfPresent(obj_id target, String name) throws InterruptedException
    {
        if (hasObjVar(target, name)) removeObjVar(target, name);
    }

    public void showList(obj_id player, String prompt, String title, String[] rows, String handler) throws InterruptedException
    {
        closeOldWindow(player);
        int pid = sui.listbox(getSelf(), player, prompt, sui.OK_CANCEL, title, rows, handler, true, false);
        if (pid > -1) utils.setScriptVar(player, SCRIPT_VAR + ".pid", pid);
    }

    public void closeOldWindow(obj_id player) throws InterruptedException
    {
        if (utils.hasScriptVar(player, SCRIPT_VAR + ".pid"))
        {
            forceCloseSUIPage(utils.getIntScriptVar(player, SCRIPT_VAR + ".pid"));
            utils.removeScriptVar(player, SCRIPT_VAR + ".pid");
        }
    }

    public void cleanScriptVars(obj_id player) throws InterruptedException
    {
        closeOldWindow(player);
        utils.removeScriptVarTree(player, SCRIPT_VAR);
    }
}

