#!/usr/bin/env python3
"""Ice and Fire 26.3 -> 26.4, the mechanical part. Run ONCE from the checkout root, then fix the rest by hand."""
import pathlib
import re

ROOTS = ['common/src', 'fabric/src', 'neoforge/src']


def add_import(text, name):
    line = f'import {name};\n'
    if line in text:
        return text
    return re.sub(r'(?m)^(package [^\n]+\n)', lambda m: m.group(1) + line, text, count=1)


def drop_import(text, name):
    return text.replace(f'import {name};\n', '')


def sounds(t):
    if 'SoundType' not in t:
        return t
    used = re.search(r'\bSoundType\.\w+', t)
    param = re.search(r'\bSoundType (sound|SOUND_TYPE_GOLD)', t)
    t = drop_import(t, 'net.minecraft.world.level.block.SoundType')
    t = re.sub(r'\bSoundType\.(\w+)', r'BlockSoundSets.\1', t)
    t = re.sub(r'\bSoundType (sound)\b', r'ResourceKey<BlockSoundSet> \1', t)
    if used:
        t = add_import(t, 'net.minecraft.world.level.block.sounds.BlockSoundSets')
    if param:
        t = add_import(t, 'net.minecraft.world.level.block.sounds.BlockSoundSet')
        t = add_import(t, 'net.minecraft.resources.ResourceKey')
    return t


def clamp(t):
    if 'Mth.clamp(' not in t:
        return t
    t = re.sub(r'(?:net\.minecraft\.util\.)?\bMth\.clamp\(', 'IAFMath.clamp(', t)
    if 'package com.github.alexthe666.iceandfire.util;' not in t:
        t = add_import(t, 'com.github.alexthe666.iceandfire.util.IAFMath')
    if not re.search(r'\bMth\.', t):
        t = drop_import(t, 'net.minecraft.util.Mth')
    return t


def gui(t):
    if 'GuiGraphicsExtractor' not in t:
        return t
    t = drop_import(t, 'net.minecraft.client.renderer.RenderPipelines')
    if 'RenderPipelines.GUI_TEXTURED' in t:
        t = t.replace('RenderPipelines.GUI_TEXTURED', 'GuiPipeline.TEXTURED')
        t = add_import(t, 'net.minecraft.client.gui.GuiPipeline')

    # the methods lost the mouse position and the partial tick: the graphics hold them
    sig = re.compile(r'(?P<ind>[ \t]*)(?P<head>(?:public|protected) (?:final )?void (?P<name>extract(?:RenderState|Background|Contents|Labels|WidgetRenderState))'
                     r'\((?:@NotNull )?GuiGraphicsExtractor (?P<g>\w+)), int (?P<mx>\w+), int (?P<my>\w+)(?:, float (?P<pt>\w+))?\) \{\n')
    out, pos = [], 0
    for m in sig.finditer(t):
        out.append(t[pos:m.start()])
        depth, end = 1, m.end()
        while depth:
            c = t[end]
            depth += c == '{'
            depth -= c == '}'
            end += 1
        body = t[m.end():end]
        g = m['g']
        args = ', '.join(x for x in (m['mx'], m['my'], m['pt']) if x)
        body = re.sub(r'(\.extract(?:RenderState|Background|Contents|Labels)\(%s), %s\)' % (g, re.escape(args)), r'\1)', body)
        # slots draw their own tooltips now
        body = re.sub(r'[ \t]*this\.extractTooltip\(%s, %s, %s\);\n' % (g, m['mx'], m['my']), '', body)
        decl = ''
        ind = m['ind'] + '    '
        for var, typ, call in ((m['mx'], 'int', 'mouseX'), (m['my'], 'int', 'mouseY'), (m['pt'], 'float', 'partialTicks')):
            if var and re.search(r'\b%s\b' % var, body):
                decl += f'{ind}{typ} {var} = {g}.{call}();\n'
        out.append(m['ind'] + m['head'] + ') {\n' + decl + body)
        pos = end
    out.append(t[pos:])
    return ''.join(out)


def misc(t):
    t = t.replace('protected void checkFallDamage(double y, boolean onGroundIn,', 'protected void checkFallDamage(boolean onGroundIn,')
    if re.search(r'getUpdateTag\(HolderLookup\.@NotNull Provider', t):
        t = t.replace('getUpdateTag(HolderLookup.@NotNull Provider', 'getUpdateTag(HolderGetter.@NotNull Provider')
        t = add_import(t, 'net.minecraft.core.HolderGetter')
        if not re.search(r'\bHolderLookup\b(?!;)', t):
            t = drop_import(t, 'net.minecraft.core.HolderLookup')
    t = re.sub(r'\(fluid\.getType\(\) == Fluids\.LAVA \|\| fluid\.getType\(\) == Fluids\.FLOWING_LAVA\)', 'fluid.getType() == Fluids.LAVA', t)
    t = t.replace('fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER', 'fluid == Fluids.WATER')
    for block in ('GLASS', 'STONE', 'SAND'):
        for kind, acc in (('BREAK', 'breakSound'), ('PLACE', 'placeSound')):
            t = t.replace(f'SoundEvents.{block}_{kind}', f'SoundEvents.{block}.{acc}().orElseThrow().value()')
    t = re.sub(r'SimpleSoundInstance\.forUI\((IafSoundRegistry\.\w+), 1\.0F\)',
               r'SimpleSoundInstance.forUI(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(\1))', t)
    t = re.sub(r'(growlSound|hurtSound|deathSound)\(\)\.value\(\)', r'\1().map(net.minecraft.core.Holder::value).orElse(null)', t)
    return t


def slots(name, t):
    if not name.startswith(('Container', 'Hippocampus')) or 'new Slot(' not in t:
        return t
    lines = t.split('\n')
    for i, line in enumerate(lines):
        m = re.search(r'new Slot\((\w+(?:\.getInventory\(\))?), (.*)\)( \{|\);)$', line)
        if not m:
            continue
        inv, rest, tail = m.groups()
        if inv in ('playerInventory', 'player.getInventory()'):
            section = 'INVENTORY' if '* 9 + 9' in rest else 'HOTBAR'
        elif name.startswith(('ContainerDragonForge', 'ContainerLectern', 'ContainerPodium')):
            section = 'INPUT'
        elif '3 + l' in rest:
            section = 'CONTAINER'
        else:
            section = 'EQUIPMENT'
        lines[i] = line[:m.start()] + f'new Slot({inv}, {rest}, Slot.Section.{section}){tail}'
    return '\n'.join(lines)


for root in ROOTS:
    for f in pathlib.Path(root).rglob('*.java'):
        old = f.read_text(encoding='utf-8')
        new = misc(gui(clamp(sounds(old))))
        new = slots(f.name, new)
        if new != old:
            f.write_text(new, encoding='utf-8')
            print(f)
