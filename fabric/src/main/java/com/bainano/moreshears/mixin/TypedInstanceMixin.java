package com.bainano.moreshears.mixin;

import com.bainano.moreshears.item.MaterialShearsItem;
import net.minecraft.core.TypedInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让原版各处 {@code stack.is(Items.SHEARS)} 的判断把本模组的剪刀也算进去。
 *
 * <p>26.x 里剪羊毛、剪菌光体/蘑菇、剪雪傀儡/铜傀儡、雕刻南瓜、蜂巢取蜜、剪绊线、
 * 剪拴绳结等行为都直接写死 {@code itemStack.is(Items.SHEARS)}。这些判断最终都落到
 * {@link TypedInstance#is(Object)}（物品同一性比较）这一个默认方法上，所以只在这里
 * 拦一次，就能让所有材质剪刀获得与原版铁剪刀相同的交互行为，不必逐个类写 mixin。
 */
@Mixin(TypedInstance.class)
public interface TypedInstanceMixin {

	@Inject(method = "is(Ljava/lang/Object;)Z", at = @At("HEAD"), cancellable = true)
	private void moreshears$treatMaterialShearsAsShears(final Object rawType, final CallbackInfoReturnable<Boolean> cir) {
		if (rawType == Items.SHEARS
			&& (Object) this instanceof ItemStack stack
			&& stack.getItem() instanceof MaterialShearsItem) {
			cir.setReturnValue(true);
		}
	}
}
