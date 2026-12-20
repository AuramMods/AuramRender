package art.arcane.auramrender.mixin.foliage;

import art.arcane.auramrender.client.foliage.BiomeRefresh;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundChunksBiomesPacket.ChunkBiomeData;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.List;

@Mixin(ClientPacketListener.class)
abstract class BiomeRefreshMixin {
    @WrapOperation(method = "handleChunksBiomes", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/ClientChunkCache;replaceBiomes(IILnet/minecraft/network/FriendlyByteBuf;)V"))
    private void auram$compareBiomes(ClientChunkCache cache, int chunkX, int chunkZ, FriendlyByteBuf data,
                                     Operation<Void> replace, @Share("unchanged") LocalIntRef unchanged) {
        LevelChunk chunk = cache.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
        var previous = chunk == null ? null : BiomeRefresh.capture(chunk.getSections());
        replace.call(cache, chunkX, chunkZ, data);
        if (chunk != null && cache.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) == chunk
                && BiomeRefresh.unchanged(previous, chunk.getSections())) {
            unchanged.set(unchanged.get() + 1);
        }
    }

    @ModifyExpressionValue(method = "handleChunksBiomes", allow = 1,
            slice = @Slice(from = @At(value = "INVOKE", target =
                    "Lnet/minecraft/client/multiplayer/ClientLevel;onChunkLoaded(Lnet/minecraft/world/level/ChunkPos;)V")),
            at = @At(value = "INVOKE", target =
                    "Lnet/minecraft/network/protocol/game/ClientboundChunksBiomesPacket;chunkBiomeData()Ljava/util/List;"))
    private List<ChunkBiomeData> auram$skipUnchangedRedraws(List<ChunkBiomeData> columns,
                                                          @Share("unchanged") LocalIntRef unchanged) {
        return unchanged.get() == columns.size() ? List.of() : columns;
    }
}
