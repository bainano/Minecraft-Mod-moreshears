#!/usr/bin/env python3
"""生成「更多剪刀」的模型、语言文件、配方、标签与进度文件。

材质表必须和 Java 侧 com.bainano.moreshears.ShearsMaterial 保持一致
（物品 ID 与材料字符串）。改这里之后记得同步 Java 里的耐久度表。

用法：
    python tools/gen_data.py --resources src/main/resources --loader fabric
    python tools/gen_data.py --resources ..\MoreShears-Forge\src\main\resources --loader forge

两个加载器生成的资源几乎一样，只有两处差异（见 ``--loader``）：
  · Fabric 版需要自己覆盖 ``minecraft:tool/can_shear`` 战利品谓词，
    Forge 版由 Forge 用 ``CanToolPerformAction(shears_dig)`` 注册同名谓词，
    再覆盖会撞车，所以 Forge 版不生成这个文件。
  · 两个版本都会把剪刀加进 ``c:tools/shear`` 约定标签，方便其他模组识别。
"""
from __future__ import annotations

import argparse
import json
import os

MOD_ID = "moreshears"
SUPPORTED_FORMATS = [104, 129]  # 26.4.1 资源包/数据包主版本号

# id -> (英文名, 中文名, 耐久, 配方材料, 是否要求两种材料不同)
MATERIALS = {
    "wooden_shears": ("Wooden Shears", "木板剪刀", 118, "#minecraft:planks", True),
    "stone_shears": ("Stone Shears", "石剪刀", 156, "#moreshears:shears_materials/stone", True),
    "coal_shears": ("Coal Shears", "煤炭剪刀", 96, "minecraft:coal", False),
    "copper_shears": ("Copper Shears", "铜剪刀", 190, "minecraft:copper_ingot", False),
    "gold_shears": ("Golden Shears", "金剪刀", 64, "minecraft:gold_ingot", False),
    "redstone_shears": ("Redstone Shears", "红石剪刀", 168, "minecraft:redstone", False),
    "lapis_shears": ("Lapis Shears", "青金石剪刀", 208, "minecraft:lapis_lazuli", False),
    "quartz_shears": ("Quartz Shears", "石英剪刀", 224, "minecraft:quartz", False),
    "amethyst_shears": ("Amethyst Shears", "紫水晶剪刀", 320, "minecraft:amethyst_shard", False),
    "emerald_shears": ("Emerald Shears", "绿宝石剪刀", 780, "minecraft:emerald", False),
    "diamond_shears": ("Diamond Shears", "钻石剪刀", 1100, "minecraft:diamond", False),
    "netherite_shears": ("Netherite Shears", "下界合金剪刀", 1560, "minecraft:netherite_ingot", False),
}

# 「石头类方块」：粗略的石头及其衍生物，不含矿石（矿石属于矿物）。
STONE_MATERIALS = [
    "minecraft:stone",
    "minecraft:smooth_stone",
    "minecraft:cobblestone",
    "minecraft:mossy_cobblestone",
    "minecraft:deepslate",
    "minecraft:cobbled_deepslate",
    "minecraft:granite",
    "minecraft:polished_granite",
    "minecraft:diorite",
    "minecraft:polished_diorite",
    "minecraft:andesite",
    "minecraft:polished_andesite",
    "minecraft:tuff",
    "minecraft:calcite",
    "minecraft:dripstone_block",
    "minecraft:blackstone",
    "minecraft:polished_blackstone",
    "minecraft:basalt",
    "minecraft:netherrack",
    "minecraft:end_stone",
    "minecraft:polished_deepslate",
]


def write_json(path: str, data) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as handle:
        json.dump(data, handle, ensure_ascii=False, indent=2)
        handle.write("\n")


def generate(resources: str, loader: str = "fabric") -> None:
    lang_en: dict[str, str] = {}
    lang_zh: dict[str, str] = {}

    for item_id, (name_en, name_zh, durability, ingredient, different) in MATERIALS.items():
        # 物品模型（26.x 起资源包用 assets/<ns>/items/<id>.json 指向模型）
        write_json(os.path.join(resources, "assets", MOD_ID, "items", f"{item_id}.json"), {
            "model": {
                "type": "minecraft:model",
                "model": f"{MOD_ID}:item/{item_id}",
            }
        })
        write_json(os.path.join(resources, "assets", MOD_ID, "models", "item", f"{item_id}.json"), {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"{MOD_ID}:item/{item_id}"},
        })

        # 配方：两种材料斜放，和原版铁剪刀同构
        write_json(os.path.join(resources, "data", MOD_ID, "recipe", f"{item_id}.json"), {
            "type": f"{MOD_ID}:shears_crafting",
            "category": "equipment",
            "ingredient": ingredient,
            "different_ingredients": different,
            "result": {"id": f"{MOD_ID}:{item_id}", "count": 1},
        })

        # 配方书解锁进度
        unlock_id = f"{item_id}_unlock"
        write_json(os.path.join(resources, "data", MOD_ID, "advancement", "recipes", "tools", f"{unlock_id}.json"), {
            "parent": "minecraft:recipes/root",
            "criteria": {
                "has_the_recipe": {
                    "trigger": "minecraft:recipe_unlocked",
                    "conditions": {"recipes": f"{MOD_ID}:{item_id}"},
                },
                "has_material": {
                    "trigger": "minecraft:inventory_changed",
                    "conditions": {"items": [{"items": ingredient}]},
                },
            },
            "requirements": [["has_the_recipe", "has_material"]],
            "rewards": {"recipes": [f"{MOD_ID}:{item_id}"]},
        })

        lang_en[f"item.{MOD_ID}.{item_id}"] = name_en
        lang_zh[f"item.{MOD_ID}.{item_id}"] = name_zh

    # 标签名，配方查看器（REI/JEI）会显示
    lang_en[f"tag.item.{MOD_ID}.shears_materials.stone"] = "Stone Shears Materials"
    lang_zh[f"tag.item.{MOD_ID}.shears_materials.stone"] = "石剪刀材料"

    write_json(os.path.join(resources, "assets", MOD_ID, "lang", "en_us.json"), lang_en)
    write_json(os.path.join(resources, "assets", MOD_ID, "lang", "zh_cn.json"), lang_zh)

    # 石头类材料标签
    write_json(os.path.join(resources, "data", MOD_ID, "tags", "item", "shears_materials", "stone.json"), {
        "values": STONE_MATERIALS,
    })

    # 把新剪刀加进原版附魔可用标签，附魔表现与铁剪刀一致
    for tag in ("durability", "mining"):
        write_json(os.path.join(resources, "data", "minecraft", "tags", "item", "enchantable", f"{tag}.json"), {
            "values": [f"{MOD_ID}:{item_id}" for item_id in MATERIALS],
        })

    # 原版战利品里的“可以用剪刀剪”条件写死了 minecraft:shears，
    # 这里补上本模组的剪刀，剪树叶/藤蔓等掉落物才能和铁剪刀一致。
    # Forge 版不用写：Forge 已经用 CanToolPerformAction(shears_dig) 注册了同名谓词，
    # 而且本模组剪刀继承 ShearsItem，自带 shears_dig 动作。
    if loader == "fabric":
        write_json(os.path.join(resources, "data", "minecraft", "predicate", "tool", "can_shear.json"), {
            "type": "minecraft:match_tool",
            "predicate": {
                "items": ["minecraft:shears"] + [f"{MOD_ID}:{item_id}" for item_id in MATERIALS],
            },
        })

    # 约定标签：让其他模组的配方、配方查看器把新剪刀也当剪刀看
    write_json(os.path.join(resources, "data", "c", "tags", "item", "tools", "shear.json"), {
        "values": ["minecraft:shears"] + [f"{MOD_ID}:{item_id}" for item_id in MATERIALS],
    })

    print(f"生成完成：{len(MATERIALS)} 种材质（{loader}）")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--resources", default="src/main/resources")
    parser.add_argument("--loader", default="fabric", choices=["fabric", "forge"])
    args = parser.parse_args()
    generate(args.resources, args.loader)


if __name__ == "__main__":
    main()
