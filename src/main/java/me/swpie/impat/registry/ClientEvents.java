//package me.swpie.impat.registry;
//
//import me.swpie.impat.ImperfectMaterials;
//import me.swpie.impat.foundation.item.GradedItem;
//import net.minecraft.world.item.ItemStack;
//import net.neoforged.bus.api.SubscribeEvent;
//
//import net.neoforged.fml.common.EventBusSubscriber;
//import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
//
//@EventBusSubscriber(modid = ImperfectMaterials.MODID)
//public class ClientEvents {
//    @SubscribeEvent
//    public static void onTooltip(ItemTooltipEvent event) {
//        ItemStack stack = event.getItemStack();
//
//        if (stack.getItem() instanceof GradedItem gradedItem) {
//            event.getToolTip().add(gradedItem.getGrade().getTooltip());
//        }
//    }
//}
