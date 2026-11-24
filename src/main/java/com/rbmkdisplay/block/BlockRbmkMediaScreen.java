package com.rbmkdisplay.block;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * 4x3 multimedia display. Reuses the screen multiblock machinery of
 * {@link BlockRbmkScreen}: placing the controller spawns the 11 part blocks,
 * one master tile entity owns the playback state.
 */
public class BlockRbmkMediaScreen
extends BlockRbmkScreen {

    /**
     * 重置版：媒体屏仍走自己的 TESR（视频帧渲染不在本次重写范围），
     * 保持旧版隐形渲染类型，避免空模型与 TESR 叠加。
     */
    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.INVISIBLE;
    }


    public BlockRbmkMediaScreen() {
        this("rbmk_media_screen", "rbmk_media_screen");
    }

    protected BlockRbmkMediaScreen(String registryName, String unlocalizedName) {
        super(registryName, unlocalizedName);
    }

    @Override
    protected Item displayItem() {
        return ModBlocks.ITEM_RBMK_MEDIA_SCREEN;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileRbmkMediaScreen();
    }

    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return new TileRbmkMediaScreen();
    }
}
