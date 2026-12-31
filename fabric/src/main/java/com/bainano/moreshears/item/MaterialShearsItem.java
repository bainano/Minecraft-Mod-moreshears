package com.bainano.moreshears.item;

import com.bainano.moreshears.ShearsMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ShearsItem;

/**
 * 材质化剪刀。除了耐久度由 {@link ShearsMaterial} 决定以外，
 * 其余全部继承原版 {@link ShearsItem} 的逻辑，保证功能与原版铁剪刀一致。
 */
public class MaterialShearsItem extends ShearsItem {

	private final ShearsMaterial material;

	public MaterialShearsItem(final ShearsMaterial material, final Item.Properties properties) {
		super(properties);
		this.material = material;
	}

	public ShearsMaterial material() {
		return this.material;
	}
}
