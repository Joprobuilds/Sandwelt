package de.sandwelt;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class EnergyDustItem extends Item {
    public EnergyDustItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        // "Visionen": Lebewesen in der Umgebung leuchten 30 Sekunden durch Waende
        if (!level.isClientSide) {
            // Sucht: alle 30 Minuten nachlegen (nicht nach dem Wasser des Lebens)
            if (!user.getPersistentData().getBoolean("SandLife")) {
                if (!user.getPersistentData().getBoolean("SandAddicted") && user instanceof net.minecraft.world.entity.player.Player player) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                            "Du bist jetzt abhängig. Alle 30 Minuten brauchst du Kristallstaub."), false);
                }
                user.getPersistentData().putBoolean("SandAddicted", true);
                user.getPersistentData().putInt("SandTimer", 36000);
            }
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(32))) {
                if (other != user) other.addEffect(new MobEffectInstance(MobEffects.GLOWING, 600));
            }
        }
        return super.finishUsingItem(stack, level, user);
    }
}
