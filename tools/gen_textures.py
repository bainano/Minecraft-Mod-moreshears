#!/usr/bin/env python3
"""生成「更多剪刀」全部物品贴图。

思路：以原版剪刀（assets/minecraft/textures/item/shears.png）的像素形状为底，
把它的 8 色调色板按语义拆成两组：
    刀刃高光 / 刀刃亮部 / 刀刃暗部 / 刀刃最暗
    手柄亮 / 手柄中间 / 手柄暗 / 手柄最暗
每种材质给出一套自己的 8 色，逐像素替换，得到 16x16 的独立贴图。
这样每种剪刀外形与原版一致（不破坏原版识别度），但材质颜色各不相同。

原版参考图不随仓库分发，使用时用 --ref 指向从客户端 jar 里解出来的 shears.png。
"""
from __future__ import annotations

import argparse
import os
import sys

from PIL import Image

# 原版剪刀贴图的调色板 -> 语义角色
VANILLA_ROLES = {
    (0xD5, 0xD5, 0xD5): "blade_hi",
    (0xA8, 0xA8, 0xA8): "blade_mid",
    (0x70, 0x70, 0x70): "blade_low",
    (0x42, 0x42, 0x42): "blade_dark",
    (0xA6, 0x4F, 0x3F): "grip_hi",
    (0x8B, 0x43, 0x36): "grip_mid",
    (0x6F, 0x35, 0x2B): "grip_low",
    (0x5C, 0x2D, 0x1F): "grip_dark",
}

# 材质 -> (刀刃 4 色 由亮到暗, 手柄 4 色 由亮到暗, 点缀像素 {坐标: 颜色})
# 颜色全部取自对应原版材质的官方贴图色域，保证和原版风格一致。
MATERIALS = {
    "wooden_shears": (
        ["c9a06a", "a67c52", "7d5b3a", "573c24"],
        ["9a6b3f", "7a5230", "5e3e23", "442c18"],
        {},
    ),
    "stone_shears": (
        ["b6b6b6", "8f8f8f", "6e6e6e", "4f4f4f"],
        ["7d7d7d", "666666", "4f4f4f", "3a3a3a"],
        {(3, 10): "a8a8a8", (13, 5): "a8a8a8"},
    ),
    "copper_shears": (
        ["fc9982", "e77c56", "c15a36", "6d3421"],
        ["9c4e31", "8a4526", "6d3421", "4a2210"],
        {(11, 3): "7fc79a"},  # 铜绿
    ),
    "gold_shears": (
        ["fdf55f", "fad64a", "dc9613", "8b5a00"],
        ["b26411", "9a530f", "7d3f08", "5c2c05"],
        {(10, 3): "fffbc0"},
    ),
    "lapis_shears": (
        ["5a82e2", "345ec3", "1c53a8", "052463"],
        ["1a3d8f", "12408b", "0d2d6b", "052463"],
        {(4, 9): "ffd94a"},  # 青金石里的金色小点
    ),
    "quartz_shears": (
        ["f4efe8", "d4caba", "b3a091", "6f5d5a"],
        ["897b73", "6f5d5a", "5a4b47", "42332f"],
        {(8, 4): "f0cdd6"},
    ),
    "amethyst_shears": (
        ["cfa0f3", "b38ef3", "8d6acc", "54398a"],
        ["6f4fab", "54398a", "452a70", "2e1b4d"],
        {(12, 4): "fecbe6"},
    ),
    "emerald_shears": (
        ["affdcd", "41f384", "17dd62", "005300"],
        ["00aa2c", "007a20", "005300", "001a00"],
        {(9, 4): "d6ffe6"},
    ),
    "diamond_shears": (
        ["a1fbe8", "4aedd9", "20c5b5", "11727a"],
        ["11727a", "145e53", "0d4545", "072a2a"],
        {(10, 4): "ffffff"},
    ),
    "netherite_shears": (
        ["5a575a", "3b393b", "31292a", "111111"],
        ["3c3232", "2a2222", "1a1414", "0d0a0a"],
        {(5, 8): "7a6f74"},  # 下界合金的紫灰反光
    ),
}

ROLE_ORDER = ["blade_hi", "blade_mid", "blade_low", "blade_dark",
              "grip_hi", "grip_mid", "grip_low", "grip_dark"]


def build_palette(blade, grip):
    mapping = {}
    for role, hex_color in zip(ROLE_ORDER, list(blade) + list(grip)):
        rgb = tuple(int(hex_color[i:i + 2], 16) for i in (0, 2, 4))
        mapping[role] = rgb + (255,)
    return mapping


def recolor(base: Image.Image, mapping, accents):
    out = Image.new("RGBA", base.size, (0, 0, 0, 0))
    for y in range(base.size[1]):
        for x in range(base.size[0]):
            r, g, b, a = base.getpixel((x, y))
            if a == 0:
                continue
            role = VANILLA_ROLES.get((r, g, b))
            if role is None:
                # 原版图里出现的其它颜色（理论上没有）：按亮度就近映射到刀刃最暗色
                role = "blade_dark"
            out.putpixel((x, y), mapping[role])
    for (x, y), hex_color in accents.items():
        rgb = tuple(int(hex_color[i:i + 2], 16) for i in (0, 2, 4))
        if out.getpixel((x, y))[3] != 0:
            out.putpixel((x, y), rgb + (255,))
    return out


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--ref", required=True, help="原版 shears.png 路径")
    parser.add_argument("--out", required=True, help="输出贴图目录")
    parser.add_argument("--preview", default=None, help="可选：拼一张预览大图")
    parser.add_argument("--docs", default=None, help="可选：把每张贴图放大后另存一份到该目录，供 README / Release 说明引用")
    args = parser.parse_args()

    if not os.path.isfile(args.ref):
        sys.exit(f"找不到原版参考贴图: {args.ref}")

    base = Image.open(args.ref).convert("RGBA")
    if base.size != (16, 16):
        sys.exit(f"原版剪刀贴图应为 16x16，实际 {base.size}")

    os.makedirs(args.out, exist_ok=True)
    if args.docs:
        os.makedirs(args.docs, exist_ok=True)

    # 预览图用透明底，方便直接放进 README（深浅主题都不会糊一层底色）
    columns = 5
    rows = (len(MATERIALS) + columns - 1) // columns
    cell, gap = 16, 4
    preview = Image.new(
        "RGBA",
        (columns * cell + (columns - 1) * gap, rows * cell + (rows - 1) * gap),
        (0, 0, 0, 0),
    )
    for index, (item_id, (blade, grip, accents)) in enumerate(MATERIALS.items()):
        mapping = build_palette(blade, grip)
        tex = recolor(base, mapping, accents)
        tex.save(os.path.join(args.out, f"{item_id}.png"))
        preview.paste(tex, ((index % columns) * (cell + gap), (index // columns) * (cell + gap)), tex)
        if args.docs:
            # 16x16 直接贴进说明书会糊成一团，放大 6 倍保留像素边缘
            tex.resize((cell * 6, cell * 6), Image.NEAREST).save(os.path.join(args.docs, f"{item_id}.png"))
        print(f"写入 {item_id}.png")

    if args.preview:
        preview.resize((preview.width * 8, preview.height * 8), Image.NEAREST).save(args.preview)
        print(f"预览图: {args.preview}")


if __name__ == "__main__":
    main()
