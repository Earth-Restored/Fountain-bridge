package micheal65536.fountain.preview;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.cloudburstmc.nbt.NBTInputStream;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.zip.DataFormatException;
import java.util.zip.GZIPInputStream;
import java.util.zip.Inflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

class ServerDataZip {
	@NotNull
	public static ServerDataZip read(@NotNull InputStream inputStream) throws IOException {
		return new ServerDataZip(inputStream);
	}

	private final HashMap<String, byte[]> files = new HashMap<>();

	private ServerDataZip(@NotNull InputStream inputStream) throws IOException {
		try (ZipInputStream zipInputStream = new ZipInputStream(inputStream)) {
			for (ZipEntry zipEntry = zipInputStream.getNextEntry(); zipEntry != null; zipEntry = zipInputStream.getNextEntry()) {
				if (zipEntry.isDirectory()) {
					zipInputStream.closeEntry();
					continue;
				}

				byte[] data = zipInputStream.readAllBytes();
				this.files.put(zipEntry.getName(), data);
				zipInputStream.closeEntry();
			}
		}
	}

	@NotNull
	public NbtMap getChunkNBT(int x, int z) throws IOException {
		NbtMap nbtMap = this.getRegionChunkNBT("region", x, z);
		if (nbtMap == null) {
			throw new IOException("Chunk (%d, %d) not present in region file".formatted(x, z));
		}
		return nbtMap;
	}

	@Nullable
	public NbtMap getEntitiesChunkNBT(int x, int z) throws IOException {
		return this.getRegionChunkNBT("entities", x, z);
	}

	@Nullable
	private NbtMap getRegionChunkNBT(@NotNull String folder, int x, int z) throws IOException {
		int regionX = x >> 5;
		int regionZ = z >> 5;
		int chunkX = x & 31;
		int chunkZ = z & 31;
		int chunkIndex = (chunkZ << 5) | chunkX;

		byte[] regionData = this.files.get("%s/r.%d.%d.mca".formatted(folder, regionX, regionZ));
		if (regionData == null || regionData.length < 4096) {
			return null;
		}

		ByteBuf byteBuf = Unpooled.wrappedBuffer(regionData);

		byteBuf.skipBytes(chunkIndex * 4);
		int offset = (int) (byteBuf.readUnsignedInt() >> 8);
		if (offset == 0 || offset * 4096 + 5 > regionData.length) {
			return null;
		}

		byteBuf.resetReaderIndex();
		byteBuf.skipBytes(offset * 4096);

		int length = (int) byteBuf.readUnsignedInt();
		if (length < 1) {
			throw new IOException("Invalid chunk length %d".formatted(length));
		}

		byte compressionType = byteBuf.readByte();
		byte[] compressed = new byte[length - 1];
		byteBuf.readBytes(compressed);
		byte[] uncompressed = switch (compressionType) {
		case 1 -> {
			try (GZIPInputStream gzipInputStream = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
				yield gzipInputStream.readAllBytes();
			}
		}
		case 2 -> {
			Inflater inflater = new Inflater();
			try {
				inflater.setInput(compressed);
				ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
				byte[] buffer = new byte[8192];
				while (!inflater.finished()) {
					int count = inflater.inflate(buffer);
					if (count == 0) {
						if (inflater.needsInput() || inflater.needsDictionary()) {
							break;
						}
					} else {
						outputStream.write(buffer, 0, count);
					}
				}
				yield outputStream.toByteArray();
			} catch (DataFormatException exception) {
				throw new IOException("Failed to decompress zlib chunk data", exception);
			} finally {
				inflater.end();
			}
		}
		case 3 -> compressed;
		default -> throw new IOException("Invalid compression type %d".formatted(compressionType));
		};

		try (NBTInputStream nbtInputStream = NbtUtils.createReader(new ByteArrayInputStream(uncompressed))) {
			Object tag = nbtInputStream.readTag();
			if (!(tag instanceof NbtMap nbtMap)) {
				throw new IOException("Could not decode NBT data");
			}
			return nbtMap;
		}
	}
}
