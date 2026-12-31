package com.bainano.moreshears;

import java.util.List;

/**
 * 一种剪刀材质：材料来源、是否要求两种材料不同、耐久度。
 *
 * <p>字段 {@code ingredient} 用字符串描述配方材料，写法和配方 JSON 一致：
 * <ul>
 *   <li>{@code "#minecraft:planks"} —— 物品标签，标签里任意物品都算材料</li>
 *   <li>{@code "minecraft:coal"} —— 单个物品</li>
 * </ul>
 *
 * <p>木板与石头类材料“无种类限制、但必须是两种不同材料”，所以
 * {@code differentIngredients} 为 true；矿物则必须用同一种矿物做两半，
 * 因此每种矿物各有一把自己的剪刀。
 */
public record ShearsMaterial(String id, String ingredient, boolean differentIngredients, int durability) {

	/** 木板剪刀：任意两种不同木板。耐久接近木质工具的量级。 */
	public static final ShearsMaterial WOODEN = new ShearsMaterial("wooden_shears", "#minecraft:planks", true, 118);

	/** 石剪刀：任意两种不同的石头类方块。 */
	public static final ShearsMaterial STONE = new ShearsMaterial("stone_shears", "#moreshears:shears_materials/stone", true, 156);

	public static final ShearsMaterial COAL = new ShearsMaterial("coal_shears", "minecraft:coal", false, 96);
	public static final ShearsMaterial COPPER = new ShearsMaterial("copper_shears", "minecraft:copper_ingot", false, 190);
	public static final ShearsMaterial GOLD = new ShearsMaterial("gold_shears", "minecraft:gold_ingot", false, 64);
	public static final ShearsMaterial REDSTONE = new ShearsMaterial("redstone_shears", "minecraft:redstone", false, 168);
	public static final ShearsMaterial LAPIS = new ShearsMaterial("lapis_shears", "minecraft:lapis_lazuli", false, 208);
	public static final ShearsMaterial QUARTZ = new ShearsMaterial("quartz_shears", "minecraft:quartz", false, 224);
	public static final ShearsMaterial AMETHYST = new ShearsMaterial("amethyst_shears", "minecraft:amethyst_shard", false, 320);
	public static final ShearsMaterial EMERALD = new ShearsMaterial("emerald_shears", "minecraft:emerald", false, 780);
	public static final ShearsMaterial DIAMOND = new ShearsMaterial("diamond_shears", "minecraft:diamond", false, 1100);
	public static final ShearsMaterial NETHERITE = new ShearsMaterial("netherite_shears", "minecraft:netherite_ingot", false, 1560);

	/** 全部材质，顺序即创造模式物品栏中的顺序。 */
	public static final List<ShearsMaterial> ALL = List.of(
		WOODEN, STONE, COAL, COPPER, GOLD, REDSTONE, LAPIS, QUARTZ, AMETHYST, EMERALD, DIAMOND, NETHERITE
	);

	public boolean isTag() {
		return this.ingredient.startsWith("#");
	}

	/** 去掉 "#" 之后的标签/物品 ID。 */
	public String ingredientId() {
		return isTag() ? this.ingredient.substring(1) : this.ingredient;
	}
}
