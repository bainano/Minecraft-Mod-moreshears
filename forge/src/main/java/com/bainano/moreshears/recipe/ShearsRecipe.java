package com.bainano.moreshears.recipe;

import com.bainano.moreshears.MoreShears;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;

/**
 * 剪刀配方：和原版铁剪刀一样，两种材料各占一格、斜着放。
 *
 * <pre>
 *   . #
 *   # .
 * </pre>
 *
 * <p>直接<b>继承原版 {@link ShapedRecipe}</b>，只是多一个 {@code different_ingredients} 开关：
 * <ol>
 *   <li>两格可以来自同一个物品标签（木板、石头），</li>
 *   <li>{@code different_ingredients} 为 true 时，两格必须是<b>不同</b>的物品
 *       （“任意两种不同类型的木板”）。</li>
 * </ol>
 *
 * <p>必须是有序配方（{@code ShapedRecipe}）而不是自定义的普通配方，否则配方书（recipe book）
 * 无法知道这是 2×2 的图案，会按“整格一排”把材料摆到同一行上（{@code PlaceRecipeHelper}
 * 只对 {@code ShapedRecipe} 取图案宽高）。
 *
 * <p>匹配依旧走原版的 {@link ShapedRecipePattern}，镜像由图案自身的对称判断处理，
 * 所以左斜、右斜都能合成。
 */
public class ShearsRecipe extends ShapedRecipe {

	public static final MapCodec<ShearsRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
		CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(recipe -> recipe.bookInfo),
		ShapedRecipePattern.MAP_CODEC.forGetter(ShearsRecipe::pattern),
		Codec.BOOL.optionalFieldOf("different_ingredients", false).forGetter(ShearsRecipe::requiresDifferentIngredients),
		ItemStackTemplate.CODEC.fieldOf("result").forGetter(ShearsRecipe::resultTemplate)
	).apply(instance, ShearsRecipe::new));

	@SuppressWarnings("deprecation")
	public static final StreamCodec<RegistryFriendlyByteBuf, ShearsRecipe> STREAM_CODEC = StreamCodec.composite(
		Recipe.CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
		CraftingRecipe.CraftingBookInfo.STREAM_CODEC, recipe -> recipe.bookInfo,
		ShapedRecipePattern.STREAM_CODEC, ShearsRecipe::pattern,
		ByteBufCodecs.BOOL, ShearsRecipe::requiresDifferentIngredients,
		ItemStackTemplate.STREAM_CODEC, ShearsRecipe::resultTemplate,
		ShearsRecipe::new
	);

	private final ShapedRecipePattern pattern;
	private final boolean differentIngredients;
	private final ItemStackTemplate result;

	public ShearsRecipe(
		final Recipe.CommonInfo commonInfo,
		final CraftingRecipe.CraftingBookInfo bookInfo,
		final ShapedRecipePattern pattern,
		final boolean differentIngredients,
		final ItemStackTemplate result
	) {
		super(commonInfo, bookInfo, pattern, result);
		this.pattern = pattern;
		this.differentIngredients = differentIngredients;
		this.result = result;
	}

	/**
	 * {@link ShapedRecipe#getSerializer()} 的返回类型被写死成 {@code RecipeSerializer<ShapedRecipe>}，
	 * 泛型不协变，这里只能收窄转换回自己的序列化器（配方类型 id 仍是 {@code moreshears:shears_crafting}）。
	 */
	@SuppressWarnings("unchecked")
	@Override
	public RecipeSerializer<ShapedRecipe> getSerializer() {
		return (RecipeSerializer<ShapedRecipe>) (RecipeSerializer<?>) MoreShears.SHEARS_RECIPE_SERIALIZER;
	}

	@Override
	public boolean matches(final CraftingInput input, final Level level) {
		// 图案本身（2x2、斜放、两格都有材料、镜像）交给原版判定
		if (!super.matches(input, level)) {
			return false;
		}

		return !this.differentIngredients || this.inputsDiffer(input);
	}

	/** 网格里恰好两个材料，且不是同一种物品。 */
	private boolean inputsDiffer(final CraftingInput input) {
		ItemStack first = ItemStack.EMPTY;
		ItemStack second = ItemStack.EMPTY;

		for (int slot = 0; slot < input.size(); slot++) {
			ItemStack stack = input.getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}

			if (first.isEmpty()) {
				first = stack;
			} else if (second.isEmpty()) {
				second = stack;
			} else {
				return false;
			}
		}

		return !first.isEmpty() && !second.isEmpty() && !ItemStack.isSameItem(first, second);
	}

	public ShapedRecipePattern pattern() {
		return this.pattern;
	}

	public boolean requiresDifferentIngredients() {
		return this.differentIngredients;
	}

	public ItemStackTemplate resultTemplate() {
		return this.result;
	}
}
