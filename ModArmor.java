package de.sandwelt;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

public enum ModArmor implements ArmorMaterial {
    // Name, Haltbarkeit, Helm, Brust, Beine, Stiefel, Haerte
    BLACK("sandwelt:black", 24, 3, 7, 5, 2, 1.0f),
    SUIT("sandwelt:suit", 40, 4, 9, 7, 4, 3.0f);

    private final String name;
    private final int durability, helmet, chest, legs, boots;
    private final float toughness;

    ModArmor(String name, int durability, int helmet, int chest, int legs, int boots, float toughness) {
        this.name = name;
        this.durability = durability;
        this.helmet = helmet;
        this.chest = chest;
        this.legs = legs;
        this.boots = boots;
        this.toughness = toughness;
    }

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return durability * switch (type) {
            case HELMET -> 11;
            case CHESTPLATE -> 16;
            case LEGGINGS -> 15;
            case BOOTS -> 13;
        };
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> helmet;
            case CHESTPLATE -> chest;
            case LEGGINGS -> legs;
            case BOOTS -> boots;
        };
    }

    @Override public int getEnchantmentValue() { return 12; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_IRON; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(Items.IRON_INGOT); }
    @Override public String getName() { return name; }
    @Override public float getToughness() { return toughness; }
    @Override public float getKnockbackResistance() { return 0f; }
}
