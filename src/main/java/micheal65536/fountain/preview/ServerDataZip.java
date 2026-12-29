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

	private static final int MAX_ZIP_ENTRY_BYTES = 16 * 1024 * 1024;
	private static final long MAX_ZIP_TOTAL_BYTES = 32L * 1024 * 1024;
	private static final int MAX_CHUNK_NBT_BYTES = 16 * 1024 * 1024;

	private final HashMap<String, byte[]> files = new HashMap<>();

	private ServerDataZip(@NotNull InputStream inputStream) throws IOException {
		long totalRead = 0;
		byte[] buffer = new byte[8192];
		try (ZipInputStream zipInputStream = new ZipInputStream(inputStream)) {
			for (ZipEntry zipEntry = zipInputStream.getNextEntry(); zipEntry != null; zipEntry = zipInputStream.getNextEntry()) {
				if (zipEntry.isDirectory()) {
					zipInputStream.closeEntry();
					continue;
				}

				ByteArrayOutputStream entryOut = new ByteArrayOutputStream();
				int entryRead = 0;
				int count;
				while ((count = zipInputStream.read(buffer)) != -1) {
					entryRead += count;
					totalRead += count;
					if (entryRead > MAX_ZIP_ENTRY_BYTES || totalRead > MAX_ZIP_TOTAL_BYTES) {
						throw new IOException("Server data zip exceeds maximum allowed decompressed size");
					}
					entryOut.write(buffer, 0, count);
				}
				this.files.put(zipEntry.getName(), entryOut.toByteArray());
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
		if (length < 1 || length - 1 > byteBuf.readableBytes() - 1) {
			throw new IOException("Invalid chunk length %d".formatted(length));
		}

		byte compressionType = byteBuf.readByte();
		byte[] compressed = new byte[length - 1];
		byteBuf.readBytes(compressed);
		byte[] uncompressed = switch (compressionType) {
		case 1 -> {
			try (GZIPInputStream gzipInputStream = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
				ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
				byte[] buffer = new byte[8192];
				int total = 0;
				int count;
				while ((count = gzipInputStream.read(buffer)) != -1) {
					total += count;
					if (total > MAX_CHUNK_NBT_BYTES) {
						throw new IOException("Decompressed gzip chunk exceeds limit");
					}
					outputStream.write(buffer, 0, count);
				}
				yield outputStream.toByteArray();
			}
		}
		case 2 -> {
			Inflater inflater = new Inflater();
			try {
				inflater.setInput(compressed);
				ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
				byte[] buffer = new byte[8192];
				int total = 0;
				while (!inflater.finished()) {
					int count = inflater.inflate(buffer);
					if (count == 0) {
						if (inflater.needsInput() || inflater.needsDictionary()) {
							break;
						}
					} else {
						total += count;
						if (total > MAX_CHUNK_NBT_BYTES) {
							throw new IOException("Decompressed zlib chunk exceeds limit");
						}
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
