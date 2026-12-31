package com.bainano.moreshears.recipe;

import java.util.List;
import java.util.Optional;

import com.bainano.moreshears.MoreShears;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;

/**
 * 剪刀配方：和原版铁剪刀一样，两种材料各占一格、斜着放。
 *
 * <pre>
 *   . #
 *   # .
 * </pre>
 *
 * <p>和原版 {@link net.minecraft.world.item.crafting.ShapedRecipe} 的区别只有两点：
 * <ol>
 *   <li>两格允许来自同一个物品标签（例如木板、石头），</li>
 *   <li>{@code different_ingredients} 为 true 时，两格必须是<b>不同</b>的物品
 *       （“任意两种不同类型的木板”）。</li>
 * </ol>
 *
 * <p>匹配时两种斜向都接受（原版的镜像由 {@code ShapedRecipePattern} 内的对称判断处理），
 * 因此左斜、右斜都能合成。
 */
public class ShearsRecipe extends NormalCraftingRecipe {

	public static final MapCodec<ShearsRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
		CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(recipe -> recipe.bookInfo),
		Ingredient.CODEC.fieldOf("ingredient").forGetter(recipe -> recipe.ingredient),
		Codec.BOOL.optionalFieldOf("different_ingredients", false).forGetter(recipe -> recipe.differentIngredients),
		ItemStackTemplate.CODEC.fieldOf("result").forGetter(recipe -> recipe.result)
	).apply(instance, ShearsRecipe::new));

	@SuppressWarnings("deprecation")
	public static final StreamCodec<RegistryFriendlyByteBuf, ShearsRecipe> STREAM_CODEC = StreamCodec.composite(
		Recipe.CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
		CraftingRecipe.CraftingBookInfo.STREAM_CODEC, recipe -> recipe.bookInfo,
		Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.ingredient,
		ByteBufCodecs.BOOL, recipe -> recipe.differentIngredients,
		ItemStackTemplate.STREAM_CODEC, recipe -> recipe.result,
		ShearsRecipe::new
	);

	private final Ingredient ingredient;
	private final boolean differentIngredients;
	private final ItemStackTemplate result;

	public ShearsRecipe(
		final Recipe.CommonInfo commonInfo,
		final CraftingRecipe.CraftingBookInfo bookInfo,
		final Ingredient ingredient,
		final boolean differentIngredients,
		final ItemStackTemplate result
	) {
		super(commonInfo, bookInfo);
		this.ingredient = ingredient;
		this.differentIngredients = differentIngredients;
		this.result = result;
	}

	@Override
	public RecipeSerializer<ShearsRecipe> getSerializer() {
		return MoreShears.SHEARS_RECIPE_SERIALIZER;
	}

	@Override
	public boolean matches(final CraftingInput input, final Level level) {
		// 输入已被 CraftingInput 归一化到非空格子的最小包围盒，剪刀配方只可能是 2x2 且恰好 2 个材料
		if (input.ingredientCount() != 2 || input.width() != 2 || input.height() != 2) {
			return false;
		}

		return this.matchesDiagonal(input, false) || this.matchesDiagonal(input, true);
	}

	/** {@code flipped} 为 true 时检查 "/" 方向，否则检查 "\" 方向。 */
	private boolean matchesDiagonal(final CraftingInput input, final boolean flipped) {
		ItemStack first = flipped ? input.getItem(0, 0) : input.getItem(1, 0);
		ItemStack second = flipped ? input.getItem(1, 1) : input.getItem(0, 1);
		if (first.isEmpty() || second.isEmpty()) {
			return false;
		}

		if (!this.ingredient.test(first) || !this.ingredient.test(second)) {
			return false;
		}

		return !this.differentIngredients || !ItemStack.isSameItem(first, second);
	}

	@Override
	public ItemStack assemble(final CraftingInput input) {
		return this.result.create();
	}

	@Override
	protected PlacementInfo createPlacementInfo() {
		return PlacementInfo.createFromOptionals(List.of(
			Optional.empty(),
			Optional.of(this.ingredient),
			Optional.of(this.ingredient),
			Optional.empty()
		));
	}

	@Override
	public List<RecipeDisplay> display() {
		List<SlotDisplay> ingredients = List.of(
			SlotDisplay.Empty.INSTANCE,
			this.ingredient.display(),
			this.ingredient.display(),
			SlotDisplay.Empty.INSTANCE
		);
		return List.of(new ShapedCraftingRecipeDisplay(
			2,
			2,
			ingredients,
			new SlotDisplay.ItemStackSlotDisplay(this.result),
			new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)
		));
	}

	/** 供自检使用的材料判定。 */
	public Ingredient ingredient() {
		return this.ingredient;
	}

	public boolean requiresDifferentIngredients() {
		return this.differentIngredients;
	}

	public ItemStackTemplate resultTemplate() {
		return this.result;
	}
}
