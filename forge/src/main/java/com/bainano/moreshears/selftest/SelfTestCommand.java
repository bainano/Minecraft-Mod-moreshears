package com.bainano.moreshears.selftest;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.bainano.moreshears.MoreShears;
import com.bainano.moreshears.ShearsMaterial;
import com.bainano.moreshears.item.MaterialShearsItem;
import com.bainano.moreshears.recipe.ShearsRecipe;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.recipebook.PlaceRecipeHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ToolActions;

/**
 * 服务端自检：{@code /moreshears selftest}。
 *
 * <p>和 Fabric 版同一套思路，只是把「原版剪刀判定」换成 Forge 的动作检查：
 * Forge 把原版写死的 {@code is(Items.SHEARS)} 全部换成
 * {@code canPerformAction(ToolActions.SHEARS_HARVEST / SHEARS_CARVE / SHEARS_DIG ...)}，
 * 所以这里直接断言这些动作可用，等价于断言剪羊毛、雕南瓜、剪树叶都会生效。
 *
 * <p>检查项：
 * <ol>
 *   <li>配方正例：每种材料的全部组合、两种斜向；</li>
 *   <li>负例：同种材料、横放、两种不同矿物；</li>
 *   <li>原版兼容：铁剪刀配方照旧，圆石 + 闪长岩仍产出安山岩；</li>
 *   <li>物品属性：耐久、{@code minecraft:tool} / 发射器组件与原版一致，剪刀动作齐全；</li>
 *   <li>实际使用：拿每把剪刀真的剪一只羊、雕一个南瓜。</li>
 * </ol>
 */
public final class SelfTestCommand {

	private SelfTestCommand() {
	}

	public static int run(final CommandSourceStack source) {
		ServerLevel level = source.getLevel();
		RecipeManager recipes = source.getServer().getRecipeManager();
		BlockPos origin = BlockPos.containing(source.getPosition());
		List<String> failures = new ArrayList<>();
		int checks = 0;

		checks += checkMaterialRecipes(recipes, level, failures);
		checks += checkNegativeCases(recipes, level, failures);
		checks += checkVanillaCompatibility(recipes, level, failures);
		checks += checkRecipeBookPlacement(recipes, failures);
		checks += checkMenuCrafting(level, origin, failures);
		checks += checkItems(failures);
		checks += checkRealUsage(level, origin, failures);

		if (failures.isEmpty()) {
			int passed = checks;
			source.sendSuccess(() -> Component.literal(
				"[More Shears] 自检通过：" + passed + " 项检查全部成功（配方 / 负例 / 原版兼容 / 配方书摆放 / 真实界面合成 / 物品属性 / 剪羊毛 / 雕南瓜）"
			), false);
			return passed;
		}

		int passed = checks;
		int failed = failures.size();
		source.sendSuccess(() -> Component.literal(
			"[More Shears] 自检失败：" + failed + " / " + passed + " 项不通过"
		), false);
		for (String failure : failures) {
			source.sendSuccess(() -> Component.literal("  - " + failure), false);
		}

		return 0;
	}

	// ---------------------------------------------------------------- 配方正例

	private static int checkMaterialRecipes(final RecipeManager recipes, final Level level, final List<String> failures) {
		int checks = 0;

		for (ShearsMaterial material : ShearsMaterial.ALL) {
			Item expected = MoreShears.item(material.id());
			List<Item> candidates = candidatesOf(material, failures);
			if (expected == null || candidates == null) {
				continue;
			}

			if (material.differentIngredients()) {
				for (Item first : candidates) {
					for (Item second : candidates) {
						if (first == second) {
							continue;
						}

						checks += expectCraft(recipes, level, first, second, expected, failures);
					}
				}
			} else {
				for (Item item : candidates) {
					checks += expectCraft(recipes, level, item, item, expected, failures);
				}
			}
		}

		return checks;
	}

	private static int expectCraft(
		final RecipeManager recipes,
		final Level level,
		final Item first,
		final Item second,
		final Item expected,
		final List<String> failures
	) {
		int checks = 0;

		// 原版自带的无序配方（圆石 + 闪长岩 = 安山岩）会盖过石剪刀，这是有意的原版优先。
		Item conflictResult = vanillaConflictResult(first, second);

		for (boolean flipped : new boolean[] {false, true}) {
			checks++;
			Optional<Item> result = crafted(recipes, level, grid(first, second, flipped));

			if (conflictResult != null) {
				if (result.isEmpty() || result.get() != conflictResult) {
					failures.add(String.format(
						"原版配方被破坏：%s + %s 应仍产出 %s，实际 %s",
						idOf(first), idOf(second), idOf(conflictResult),
						result.map(SelfTestCommand::idOf).orElse("无产出")
					));
				}

				continue;
			}

			if (result.isEmpty() || result.get() != expected) {
				failures.add(String.format(
					"配方未触发：%s + %s 应产出 %s，实际 %s",
					idOf(first), idOf(second), idOf(expected),
					result.map(SelfTestCommand::idOf).orElse("无产出")
				));
			}
		}

		return checks;
	}

	/** 原版里同样“两种材料、任意摆放”的配方会先于本模组命中：只有圆石 + 闪长岩 → 安山岩。 */
	private static Item vanillaConflictResult(final Item first, final Item second) {
		boolean cobbleDiorite = (first == Items.COBBLESTONE && second == Items.DIORITE)
			|| (first == Items.DIORITE && second == Items.COBBLESTONE);
		return cobbleDiorite ? Items.ANDESITE : null;
	}

	// ---------------------------------------------------------------- 负例

	private static int checkNegativeCases(final RecipeManager recipes, final Level level, final List<String> failures) {
		int checks = 0;

		for (ShearsMaterial material : ShearsMaterial.ALL) {
			if (!material.differentIngredients()) {
				continue;
			}

			List<Item> candidates = candidatesOf(material, failures);
			if (candidates == null) {
				continue;
			}

			for (Item item : candidates) {
				checks++;
				Optional<Item> result = crafted(recipes, level, grid(item, item, false));
				if (result.isPresent() && isModShears(result.get())) {
					failures.add(String.format("负例失败：同种材料 %s 不应合成本模组剪刀", idOf(item)));
				}
			}
		}

		checks++;
		CraftingInput horizontal = CraftingInput.of(2, 1, List.of(
			new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.SPRUCE_PLANKS)
		));
		Optional<Item> horizontalResult = crafted(recipes, level, horizontal);
		if (horizontalResult.isPresent() && isModShears(horizontalResult.get())) {
			failures.add("负例失败：两块木板横着放不应合成本模组剪刀");
		}

		checks++;
		Optional<Item> mixed = crafted(recipes, level, grid(Items.COAL, Items.DIAMOND, false));
		if (mixed.isPresent() && isModShears(mixed.get())) {
			failures.add("负例失败：煤炭 + 钻石不应合成本模组剪刀");
		}

		return checks;
	}

	// ---------------------------------------------------------------- 原版兼容

	private static int checkVanillaCompatibility(final RecipeManager recipes, final Level level, final List<String> failures) {
		int checks = 0;
		for (boolean flipped : new boolean[] {false, true}) {
			checks++;
			Optional<Item> result = crafted(recipes, level, grid(Items.IRON_INGOT, Items.IRON_INGOT, flipped));
			if (result.isEmpty() || result.get() != Items.SHEARS) {
				failures.add("原版铁剪刀配方失效：" + result.map(SelfTestCommand::idOf).orElse("无产出"));
			}
		}

		return checks;
	}

	// ---------------------------------------------------------------- 配方书摆放

	/**
	 * 配方书点击配方后，材料必须被摆成 2x2 的斜放。
	 *
	 * <p>{@link PlaceRecipeHelper} 只对 {@code ShapedRecipe} 取图案宽高，其它配方一律按“整格一排”处理，
	 * 表现出来就是两格材料横在头一行——这正是 1.0.0 的问题。
	 */
	private static int checkRecipeBookPlacement(final RecipeManager recipes, final List<String> failures) {
		int checks = 0;

		for (ShearsMaterial material : ShearsMaterial.ALL) {
			checks++;
			ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, MoreShears.id(material.id()));
			Optional<RecipeHolder<?>> holder = recipes.byKey(key);
			if (holder.isEmpty()) {
				failures.add("配方缺失：" + material.id());
				continue;
			}

			Recipe<?> recipe = holder.get().value();
			if (!(recipe instanceof ShearsRecipe shearsRecipe)) {
				failures.add("配方不是 ShearsRecipe：" + material.id());
				continue;
			}

			if (shearsRecipe.getWidth() != 2 || shearsRecipe.getHeight() != 2) {
				failures.add("配方图案不是 2x2：" + material.id());
				continue;
			}

			List<int[]> placed = new ArrayList<>();
			PlaceRecipeHelper.placeRecipe(
				3,
				3,
				recipe,
				recipe.placementInfo().slotsToIngredientIndex(),
				(ingredientIndex, gridIndex, gridXPos, gridYPos) -> {
					if (ingredientIndex != -1) {
						placed.add(new int[] {gridXPos, gridYPos});
					}
				}
			);

			checks++;
			if (placed.size() != 2) {
				failures.add(String.format("配方书应摆 2 格材料，实际 %d 格（%s）", placed.size(), material.id()));
				continue;
			}

			int[] first = placed.get(0);
			int[] second = placed.get(1);
			if (Math.abs(first[0] - second[0]) != 1 || Math.abs(first[1] - second[1]) != 1) {
				failures.add(String.format(
					"配方书把材料摆成了横排/竖排（%s）：(%d,%d) 与 (%d,%d)",
					material.id(), first[0], first[1], second[0], second[1]
				));
			}
		}

		return checks;
	}

	// ---------------------------------------------------------------- 真实界面合成

	/**
	 * 真的开一个合成界面，把材料摆进格子，看结果格出不出东西。
	 *
	 * <p>这条路径和玩家点背包 2x2 / 合成台 3x3 完全一致：
	 * {@code Slot#set -> Container#setChanged -> CraftingMenu.slotChangedCraftingGrid -> getRecipeFor -> assemble}。
	 */
	private static int checkMenuCrafting(final ServerLevel level, final BlockPos origin, final List<String> failures) {
		int checks = 0;
		ServerPlayer player = new ServerPlayer(
			level.getServer(),
			level,
			new GameProfile(UUID.nameUUIDFromBytes("moreshears-selftest-menu".getBytes()), "MoreShearsMenuTest"),
			ClientInformation.createDefault()
		);

		for (ShearsMaterial material : ShearsMaterial.ALL) {
			Item expected = MoreShears.item(material.id());
			List<Item> candidates = candidatesOf(material, failures);
			if (expected == null || candidates == null) {
				continue;
			}

			Item first = candidates.getFirst();
			Item second = material.differentIngredients() && candidates.size() > 1
				? candidates.get(1)
				: first;

			// 背包里的 2x2
			checks++;
			InventoryMenu inventoryMenu = new InventoryMenu(player.getInventory(), true, player);
			List<Slot> grid2 = inventoryMenu.getInputGridSlots();
			placeDiagonal(grid2, 2, first, second);
			ItemStack inventoryResult = inventoryMenu.getResultSlot().getItem().copy();
			clearGrid(grid2);
			if (inventoryResult.isEmpty() || inventoryResult.getItem() != expected) {
				failures.add(String.format(
					"背包 2x2 合成失败：%s + %s 应产出 %s，结果格实际 %s",
					idOf(first), idOf(second), idOf(expected),
					inventoryResult.isEmpty() ? "空" : idOf(inventoryResult.getItem())
				));
			}

			// 合成台 3x3：必须给真实方块坐标，否则 slotsChanged 里的 access.execute 不会执行
			checks++;
			CraftingMenu tableMenu = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(level, origin));
			List<Slot> grid3 = tableMenu.getInputGridSlots();
			placeDiagonal(grid3, 3, first, second);
			ItemStack tableResult = tableMenu.getResultSlot().getItem().copy();
			clearGrid(grid3);
			if (tableResult.isEmpty() || tableResult.getItem() != expected) {
				failures.add(String.format(
					"合成台 3x3 合成失败：%s + %s 应产出 %s，结果格实际 %s",
					idOf(first), idOf(second), idOf(expected),
					tableResult.isEmpty() ? "空" : idOf(tableResult.getItem())
				));
			}
		}

		return checks;
	}

	/** 把两个材料按 “\\” 斜向放进 (0,0) 与 (1,1)。 */
	private static void placeDiagonal(final List<Slot> grid, final int width, final Item first, final Item second) {
		clearGrid(grid);
		setSlot(grid.get(0), new ItemStack(first));
		setSlot(grid.get(width + 1), new ItemStack(second));
	}

	/**
	 * 往格子里放东西，触发原版的重算逻辑。
	 *
	 * <p>合成台在算出结果之后会给客户端发包，自检用的假玩家在部分加载器上并没有网络连接；
	 * 那个空指针发生在结果已经写进结果格之后，吞掉即可（真的算错会表现为结果格为空，不会被漏掉）。
	 */
	private static void setSlot(final Slot slot, final ItemStack stack) {
		try {
			slot.set(stack);
		} catch (NullPointerException ignored) {
			// see javadoc
		}
	}

	private static void clearGrid(final List<Slot> grid) {
		for (Slot slot : grid) {
			if (!slot.getItem().isEmpty()) {
				setSlot(slot, ItemStack.EMPTY);
			}
		}
	}

	// ---------------------------------------------------------------- 物品属性

	private static int checkItems(final List<String> failures) {
		int checks = 0;
		Tool vanillaTool = Items.SHEARS.components().get(DataComponents.TOOL);
		Holder<List<DispenseBehavior>> vanillaDispense = Items.SHEARS.components().get(DataComponents.DISPENSE_BEHAVIOR);

		if (vanillaTool == null) {
			failures.add("原版剪刀没有 minecraft:tool 组件，无法对比");
			return 1;
		}

		for (ShearsMaterial material : ShearsMaterial.ALL) {
			Item item = MoreShears.item(material.id());
			if (item == null) {
				failures.add("物品缺失：" + material.id());
				continue;
			}

			checks += 5;
			if (!(item instanceof ShearsItem)) {
				failures.add(material.id() + " 不是 ShearsItem，剪切逻辑会丢失");
			}

			Integer maxDamage = item.components().get(DataComponents.MAX_DAMAGE);
			if (maxDamage == null || maxDamage != material.durability()) {
				failures.add(String.format("%s 耐久度应为 %d，实际 %s", material.id(), material.durability(), maxDamage));
			}

			Tool tool = item.components().get(DataComponents.TOOL);
			if (tool == null || !tool.equals(vanillaTool)) {
				failures.add(material.id() + " 的 minecraft:tool 组件与原版剪刀不一致");
			}

			Holder<List<DispenseBehavior>> dispense = item.components().get(DataComponents.DISPENSE_BEHAVIOR);
			if (dispense == null || !dispense.equals(vanillaDispense)) {
				failures.add(material.id() + " 的发射器行为与原版剪刀不一致");
			}

			// Forge 把原版写死的 is(Items.SHEARS) 换成了这些动作判定
			ItemStack stack = new ItemStack(item);
			boolean allActions = stack.canPerformAction(ToolActions.SHEARS_HARVEST)
				&& stack.canPerformAction(ToolActions.SHEARS_CARVE)
				&& stack.canPerformAction(ToolActions.SHEARS_DIG)
				&& stack.canPerformAction(ToolActions.SHEARS_DISARM);
			if (!allActions) {
				failures.add(material.id() + " 缺少剪刀动作，剪羊毛/雕南瓜/剪树叶会失效");
			}
		}

		return checks;
	}

	// ---------------------------------------------------------------- 实际使用

	private static int checkRealUsage(final ServerLevel level, final BlockPos origin, final List<String> failures) {
		int checks = 0;
		ServerPlayer player = new ServerPlayer(
			level.getServer(), level,
			new GameProfile(UUID.nameUUIDFromBytes("moreshears-selftest".getBytes()), "MoreShearsTest"),
			ClientInformation.createDefault()
		);

		for (ShearsMaterial material : ShearsMaterial.ALL) {
			Item item = MoreShears.item(material.id());
			if (item == null) {
				continue;
			}

			// 1) 剪羊毛
			checks++;
			ItemStack stack = new ItemStack(item);
			player.setItemInHand(InteractionHand.MAIN_HAND, stack);
			Sheep sheep = EntityTypes.SHEEP.create(level, EntitySpawnReason.COMMAND);
			if (sheep == null) {
				failures.add("无法生成测试用羊");
				continue;
			}

			sheep.setPos(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D);
			sheep.setSheared(false);
			level.addFreshEntity(sheep);
			sheep.mobInteract(player, InteractionHand.MAIN_HAND);
			boolean sheared = sheep.isSheared();
			int shearDamage = stack.getDamageValue();
			sheep.discard();

			if (!sheared) {
				failures.add(material.id() + " 无法剪羊毛");
			} else if (shearDamage != 1) {
				failures.add(material.id() + " 剪羊毛后耐久损耗应为 1，实际 " + shearDamage);
			}

			// 2) 雕刻南瓜
			checks++;
			ItemStack carveStack = new ItemStack(item);
			BlockPos pos = origin.above(2);
			level.setBlockAndUpdate(pos, Blocks.PUMPKIN.defaultBlockState());
			player.setItemInHand(InteractionHand.MAIN_HAND, carveStack);
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
			InteractionResult result = player.gameMode.useItemOn(player, level, carveStack, InteractionHand.MAIN_HAND, hit);
			boolean carved = level.getBlockState(pos).is(Blocks.CARVED_PUMPKIN);
			int carveDamage = carveStack.getDamageValue();
			level.removeBlock(pos, false);

			if (result == InteractionResult.FAIL || !carved) {
				failures.add(material.id() + " 无法雕刻南瓜（剪切交互未生效）");
			} else if (carveDamage != 1) {
				failures.add(material.id() + " 雕刻南瓜后耐久损耗应为 1，实际 " + carveDamage);
			}
		}

		return checks;
	}

	// ---------------------------------------------------------------- 工具方法

	private static List<Item> candidatesOf(final ShearsMaterial material, final List<String> failures) {
		if (material.isTag()) {
			TagKey<Item> tag = TagKey.create(Registries.ITEM, Identifier.parse(material.ingredientId()));
			Optional<? extends Iterable<Holder<Item>>> holders = BuiltInRegistries.ITEM.get(tag)
				.map(set -> (Iterable<Holder<Item>>) set);
			if (holders.isEmpty()) {
				failures.add("标签缺失：" + material.ingredientId());
				return null;
			}

			Set<Item> items = new LinkedHashSet<>();
			for (Holder<Item> holder : holders.get()) {
				items.add(holder.value());
			}

			if (items.isEmpty()) {
				failures.add("标签为空：" + material.ingredientId());
				return null;
			}

			return List.copyOf(items);
		}

		Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(material.ingredientId()));
		if (item == null) {
			failures.add("材料物品缺失：" + material.ingredientId());
			return null;
		}

		return List.of(item);
	}

	private static CraftingInput grid(final Item first, final Item second, final boolean flipped) {
		// 槽位顺序为 (0,0) (1,0) (0,1) (1,1)
		List<ItemStack> items = flipped
			? List.of(new ItemStack(first), ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(second))
			: List.of(ItemStack.EMPTY, new ItemStack(first), new ItemStack(second), ItemStack.EMPTY);
		return CraftingInput.of(2, 2, items);
	}

	private static Optional<Item> crafted(final RecipeManager recipes, final Level level, final CraftingInput input) {
		Optional<RecipeHolder<CraftingRecipe>> holder = recipes.getRecipeFor(RecipeType.CRAFTING, input, level);
		return holder.map(recipe -> recipe.value().assemble(input)).map(ItemStack::getItem);
	}

	private static boolean isModShears(final Item item) {
		return item instanceof MaterialShearsItem;
	}

	private static String idOf(final Item item) {
		return BuiltInRegistries.ITEM.getKey(item).toString();
	}
}
