package com.bainano.moreshears;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bainano.moreshears.item.MaterialShearsItem;
import com.bainano.moreshears.recipe.ShearsRecipe;
import com.bainano.moreshears.selftest.SelfTestCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * 「更多剪刀」入口。
 *
 * <p>做法上刻意贴合原版：每种剪刀都注册成 {@link ShearsItem} 的子类，并且和
 * 原版铁剪刀一样挂上 {@code minecraft:tool}、{@code minecraft:dispense_behavior}
 * 组件，因此在方块上剪羊毛/剪草、雕刻南瓜、剪蜘蛛网、发射器发射等行为都与原版一致，
 * 唯一区别是最大耐久度。
 */
public final class MoreShears implements ModInitializer {

	public static final String MOD_ID = "moreshears";

	/** 剪刀配方序列化器：一把剪刀 = 两种材料斜放。 */
	public static final RecipeSerializer<ShearsRecipe> SHEARS_RECIPE_SERIALIZER =
		new RecipeSerializer<>(ShearsRecipe.MAP_CODEC, ShearsRecipe.STREAM_CODEC);

	private static final Map<String, Item> SHEARS = new LinkedHashMap<>();

	@Override
	public void onInitialize() {
		this.registerItems();
		Registry.register(
			BuiltInRegistries.RECIPE_SERIALIZER, id("shears_crafting"), SHEARS_RECIPE_SERIALIZER
		);
		this.registerCreativeTabEntries();

		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
			dispatcher.register(Commands.literal(MOD_ID)
				.then(Commands.literal("selftest").executes(context -> SelfTestCommand.run(context.getSource())))
			)
		);
	}

	private void registerItems() {
		for (ShearsMaterial material : ShearsMaterial.ALL) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(material.id()));
			Item item = new MaterialShearsItem(material, new Item.Properties()
				.setId(key)
				.durability(material.durability())
				.delayedComponent(DataComponents.TOOL, ShearsItem::createToolProperties)
				.dispensed(DispenseBehaviorIds.SHEARS));
			SHEARS.put(material.id(), Registry.register(BuiltInRegistries.ITEM, key, item));
		}
	}

	private void registerCreativeTabEntries() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
			List<ItemStack> stacks = SHEARS.values().stream().map(ItemStack::new).toList();
			output.insertAfter(Items.SHEARS, stacks);
		});
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	/** 所有新增剪刀，按注册顺序。 */
	public static Map<String, Item> shears() {
		return Map.copyOf(SHEARS);
	}
}
