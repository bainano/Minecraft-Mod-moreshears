package com.bainano.moreshears;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import com.bainano.moreshears.item.MaterialShearsItem;
import com.bainano.moreshears.recipe.ShearsRecipe;
import com.bainano.moreshears.selftest.SelfTestCommand;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 「更多剪刀」Forge 入口。
 *
 * <p>Forge 版比 Fabric 版更省事：Forge 把原版那些写死的
 * {@code itemStack.is(Items.SHEARS)} 判定都换成了
 * {@code itemStack.canPerformAction(ToolActions.SHEARS_HARVEST / SHEARS_CARVE ...)}，
 * 而 {@link ShearsItem} 自己就声明了整套剪刀动作，所以只要继承 {@code ShearsItem}，
 * 剪羊毛、雕南瓜、剪蛛网、拴绳、蜂巢取蜜这些行为就全都自动生效，不需要任何 Mixin。
 */
@Mod(MoreShears.MOD_ID)
public final class MoreShears {

	public static final String MOD_ID = "moreshears";

	public static final DeferredRegister<Item> ITEMS =
		DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);

	public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
		DeferredRegister.create(Registries.RECIPE_SERIALIZER, MOD_ID);

	/** 剪刀配方序列化器：一把剪刀 = 两种材料斜放。 */
	public static final RecipeSerializer<ShearsRecipe> SHEARS_RECIPE_SERIALIZER =
		new RecipeSerializer<>(ShearsRecipe.MAP_CODEC, ShearsRecipe.STREAM_CODEC);

	private static final Map<String, RegistryObject<Item>> SHEARS = new LinkedHashMap<>();

	public MoreShears(final FMLJavaModLoadingContext context) {
		BusGroup modBus = context.getModBusGroup();

		for (ShearsMaterial material : ShearsMaterial.ALL) {
			SHEARS.put(material.id(), ITEMS.register(material.id(), () -> new MaterialShearsItem(material,
				new Item.Properties()
					.setId(ITEMS.key(material.id()))
					.durability(material.durability())
					.delayedComponent(DataComponents.TOOL, ShearsItem::createToolProperties)
					.dispensed(DispenseBehaviorIds.SHEARS))));
		}

		ITEMS.register(modBus);

		RECIPE_SERIALIZERS.register("shears_crafting", () -> SHEARS_RECIPE_SERIALIZER);
		RECIPE_SERIALIZERS.register(modBus);

		BuildCreativeModeTabContentsEvent.BUS.addListener(MoreShears::addCreativeEntries);

		RegisterCommandsEvent.BUS.addListener(event -> event.getDispatcher().register(
			Commands.literal(MOD_ID).then(
				Commands.literal("selftest").executes(source -> SelfTestCommand.run(source.getSource()))
			)
		));
	}

	/** 把新剪刀排在原版铁剪刀后面，保持和 Fabric 版一致的顺序。 */
	private static void addCreativeEntries(final BuildCreativeModeTabContentsEvent event) {
		if (!CreativeModeTabs.TOOLS_AND_UTILITIES.equals(event.getTabKey())) {
			return;
		}

		ItemStack anchor = new ItemStack(Items.SHEARS);
		for (RegistryObject<Item> holder : SHEARS.values()) {
			ItemStack stack = new ItemStack(holder.get());
			if (event.getEntries().putAfter(
				anchor, stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS
			) == null) {
				event.accept(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
			}

			anchor = stack;
		}
	}

	public static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	/** 所有新增剪刀，按注册顺序。 */
	public static Collection<RegistryObject<Item>> shears() {
		return SHEARS.values();
	}

	/** 按 ID 取剪刀物品，注册表里没有则返回 null。 */
	public static Item item(final String path) {
		return ForgeRegistries.ITEMS.getValue(id(path));
	}
}
