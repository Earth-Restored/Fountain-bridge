package micheal65536.fountain.preview;

import org.apache.logging.log4j.LogManager;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.geysermc.mcprotocollib.protocol.data.game.level.block.BlockEntityInfo;
import org.geysermc.mcprotocollib.protocol.data.game.level.block.BlockEntityType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import micheal65536.fountain.registry.BedrockBlocks;
import micheal65536.fountain.registry.JavaBlocks;
import micheal65536.fountain.utils.BlockEntityTranslator;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

class Chunk {
	@Nullable
	public static Chunk read(@NotNull NbtMap chunkTag) {
		try {
			return new Chunk(chunkTag);
		} catch (Exception exception) {
			LogManager.getLogger().error("Could not read chunk", exception);
			return null;
		}
	}

	public final int chunkX;
	public final int chunkZ;

	public final int[] blocks = new int[16 * 256 * 16];
	public final NbtMap[] blockEntities = new NbtMap[16 * 256 * 16];

	private Chunk(@NotNull NbtMap chunkTag) throws Exception {
		this.chunkX = chunkTag.getInt("xPos");
		this.chunkZ = chunkTag.getInt("zPos");

		JavaBlocks.BedrockMapping.BlockEntity[] blockEntityMappings = new JavaBlocks.BedrockMapping.BlockEntity[16 * 256 * 16];
		JavaBlocks.BedrockMapping.ExtraData[] extraDatas = new JavaBlocks.BedrockMapping.ExtraData[16 * 256 * 16];

		Arrays.fill(this.blocks, BedrockBlocks.AIR);
		Arrays.fill(this.blockEntities, null);
		Arrays.fill(blockEntityMappings, null);
		Arrays.fill(extraDatas, null);

		HashSet<String> alreadyNotifiedMissingBlocks = new HashSet<>();
		List<NbtMap> sections = chunkTag.getList("sections", NbtType.COMPOUND);
		for (NbtMap sectionTag : sections) {
			int subchunkY = sectionTag.getByte("Y");
			if (subchunkY < 0 || subchunkY >= 16) {
				continue;
			}

			if (!sectionTag.containsKey("block_states", NbtType.COMPOUND)) {
				continue;
			}

			NbtMap blockStatesTag = sectionTag.getCompound("block_states");

			List<NbtMap> paletteTag = blockStatesTag.getList("palette", NbtType.COMPOUND);
			ArrayList<String> javaPalette = new ArrayList<>(paletteTag.size());
			for (NbtMap paletteEntryTag : paletteTag) {
				javaPalette.add(readPaletteEntry(paletteEntryTag));
			}

			int[] javaBlocks;
			if (javaPalette.isEmpty()) {
				throw new IOException("Chunk section has empty palette");
			}
			if (!blockStatesTag.containsKey("data", NbtType.LONG_ARRAY)) {
				if (javaPalette.size() > 1) {
					throw new IOException("Chunk section has palette with more than one entry and no data");
				}

				javaBlocks = new int[4096];
				Arrays.fill(javaBlocks, 0);
			} else {
				javaBlocks = readBitArray(blockStatesTag.getLongArray("data"), javaPalette.size());
			}

			for (int x = 0; x < 16; x++) {
				for (int y = 0; y < 16; y++) {
					for (int z = 0; z < 16; z++) {
						String javaName = javaPalette.get(javaBlocks[(y * 16 + z) * 16 + x]);

						JavaBlocks.BedrockMapping bedrockMapping = JavaBlocks.getBedrockMapping(javaName);
						if (bedrockMapping == null) {
							if (alreadyNotifiedMissingBlocks.add(javaName)) {
								LogManager.getLogger().warn("Chunk contained block with no mapping {}", javaName);
							}
						}

						// TODO: how to handle waterlogged blocks???
						int bedrockId = bedrockMapping != null ? bedrockMapping.id : BedrockBlocks.AIR;
						this.blocks[(x * 256 + (y + subchunkY * 16)) * 16 + z] = bedrockId;

						JavaBlocks.BedrockMapping.BlockEntity blockEntityMapping = bedrockMapping != null && bedrockMapping.blockEntity != null ? bedrockMapping.blockEntity : null;
						NbtMap bedrockBlockEntityData = blockEntityMapping != null ? BlockEntityTranslator.translateBlockEntity(blockEntityMapping, null) : null;
						if (bedrockBlockEntityData != null) {
							bedrockBlockEntityData = bedrockBlockEntityData.toBuilder().putInt("x", x + this.chunkX * 16).putInt("y", y + subchunkY * 16).putInt("z", z + this.chunkZ * 16).putBoolean("isMovable", false).build();
						}
						this.blockEntities[(x * 256 + (y + subchunkY * 16)) * 16 + z] = bedrockBlockEntityData;
						blockEntityMappings[(x * 256 + (y + subchunkY * 16)) * 16 + z] = blockEntityMapping;

						extraDatas[(x * 256 + (y + subchunkY * 16)) * 16 + z] = bedrockMapping != null ? bedrockMapping.extraData : null;
					}
				}
			}
		}

		if (chunkTag.containsKey("block_entities", NbtType.LIST)) {
			for (NbtMap blockEntityCompoundTag : chunkTag.getList("block_entities", NbtType.COMPOUND)) {
				int x = getChunkBlockOffset(blockEntityCompoundTag.getInt("x"));
				int y = blockEntityCompoundTag.getInt("y");
				int z = getChunkBlockOffset(blockEntityCompoundTag.getInt("z"));
				if (y < 0 || y >= 256) {
					continue;
				}
				String type = blockEntityCompoundTag.getString("id");
				BlockEntityInfo blockEntityInfo = new BlockEntityInfo(x, y, z, BlockEntityType.FURNACE, blockEntityCompoundTag); // TODO: use proper type (currently this doesn't matter for any of our translator implementations)

				JavaBlocks.BedrockMapping.BlockEntity blockEntityMapping = blockEntityMappings[(x * 256 + y) * 16 + z];
				if (blockEntityMapping == null) {
					LogManager.getLogger().debug("Ignoring block entity of type {}", type);
				}
				NbtMap bedrockBlockEntityData = blockEntityMapping != null ? BlockEntityTranslator.translateBlockEntity(blockEntityMapping, blockEntityInfo) : null;
				if (bedrockBlockEntityData != null) {
					bedrockBlockEntityData = bedrockBlockEntityData.toBuilder().putInt("x", x + this.chunkX * 16).putInt("y", y).putInt("z", z + this.chunkZ * 16).putBoolean("isMovable", false).build();
				}
				this.blockEntities[(x * 256 + y) * 16 + z] = bedrockBlockEntityData;
			}
		}
	}

	// TODO: this relies on the state tags in the block names in the Java blocks registry matching the actual server names/values and to be sorted in alphabetical order, should verify/ensure that this is the case
	@NotNull
	private static String readPaletteEntry(@NotNull NbtMap paletteEntryTag) {
		String name = paletteEntryTag.getString("Name");

		LinkedList<String> properties = new LinkedList<>();
		if (paletteEntryTag.containsKey("Properties", NbtType.COMPOUND)) {
			NbtMap propertiesTag = paletteEntryTag.getCompound("Properties");
			for (Map.Entry<String, Object> entry : propertiesTag.entrySet()) {
				properties.add(entry.getKey() + "=" + entry.getValue());
			}
		}

		if (!properties.isEmpty()) {
			name = name + "[" + String.join(",", properties.stream().sorted(String::compareTo).toArray(String[]::new)) + "]";
		}

		return name;
	}

	private static int[] readBitArray(long[] in, int maxValue) {
		int[] out = new int[4096];
		int outIndex = 0;

		int inIndex = 0;
		int inSubIndex;

		int bits = 64;
		for (int bits1 = 4; bits1 <= 64; bits1++) {
			if (maxValue <= (1 << bits1)) {
				bits = bits1;
				break;
			}
		}
		int valuesPerLong = 64 / bits;

		long currentIn = in[inIndex++];
		inSubIndex = 0;
		while (outIndex < out.length) {
			if (inSubIndex >= valuesPerLong) {
				currentIn = in[inIndex++];
				inSubIndex = 0;
			}
			long value = (currentIn >> ((inSubIndex++) * bits)) & ((1L << bits) - 1);
			out[outIndex++] = (int) value;
		}

		return out;
	}

	private static int getChunkBlockOffset(int pos) {
		return pos >= 0 ? pos % 16 : 15 - ((-pos - 1) % 16);
	}
}
