package micheal65536.fountain;

import org.geysermc.mcprotocollib.protocol.codec.MinecraftCodecHelper;
import org.geysermc.mcprotocollib.protocol.codec.MinecraftPacket;
import org.geysermc.mcprotocollib.protocol.data.game.ClientCommand;
import org.geysermc.mcprotocollib.protocol.data.game.entity.EntityEvent;
import org.geysermc.mcprotocollib.protocol.data.game.entity.attribute.Attribute;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.EntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.Equipment;
import org.geysermc.mcprotocollib.protocol.data.game.entity.object.Direction;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.Animation;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.GameMode;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.Hand;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.HandPreference;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.PlayerAction;
import org.geysermc.mcprotocollib.protocol.data.game.item.ItemStack;
import org.geysermc.mcprotocollib.protocol.data.game.level.block.BlockChangeEntry;
import org.geysermc.mcprotocollib.protocol.data.game.level.event.LevelEvent;
import org.geysermc.mcprotocollib.protocol.data.game.level.event.LevelEventData;
import org.geysermc.mcprotocollib.protocol.data.game.level.event.LevelEventType;
import org.geysermc.mcprotocollib.protocol.data.game.level.particle.Particle;
import org.geysermc.mcprotocollib.protocol.data.game.level.sound.Sound;
import org.geysermc.mcprotocollib.protocol.data.game.setting.ChatVisibility;
import org.geysermc.mcprotocollib.protocol.data.game.setting.Difficulty;
import org.geysermc.mcprotocollib.protocol.data.game.setting.SkinPart;
import org.geysermc.mcprotocollib.protocol.packet.common.serverbound.ServerboundClientInformationPacket;
import org.geysermc.mcprotocollib.protocol.packet.common.serverbound.ServerboundCustomPayloadPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundLoginPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoRemovePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoUpdatePacket;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntry;
import org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundTakeItemEntityPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.inventory.ClientboundContainerSetContentPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.inventory.ClientboundContainerSetSlotPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundBlockDestructionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundBlockEntityDataPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundBlockEventPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundLevelChunkWithLightPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundClientCommandPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.ServerboundPlayerActionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.ServerboundSetCarriedItemPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.ServerboundUseItemOnPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.ServerboundUseItemPacket;
import org.geysermc.mcprotocollib.protocol.data.game.RegistryEntry;
import org.geysermc.mcprotocollib.network.tcp.TcpClientSession;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.Unpooled;
import org.apache.logging.log4j.LogManager;
import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.math.vector.Vector3d;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.math.vector.Vector4f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.protocol.bedrock.BedrockSession;
import org.cloudburstmc.protocol.bedrock.data.GamePublishSetting;
import org.cloudburstmc.protocol.bedrock.data.GameRuleData;
import org.cloudburstmc.protocol.bedrock.data.GameType;
import org.cloudburstmc.protocol.bedrock.data.GenoaBlockDropReward;
import org.cloudburstmc.protocol.bedrock.data.GenoaItemAwardedNotification;
import org.cloudburstmc.protocol.bedrock.data.GenoaMolangVariable;
import org.cloudburstmc.protocol.bedrock.data.GenoaRewardSummaryItem;
import org.cloudburstmc.protocol.bedrock.data.GenoaRewardedItem;
import org.cloudburstmc.protocol.bedrock.data.PlayerPermission;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.InventoryTransactionType;
import org.cloudburstmc.protocol.bedrock.packet.AnimatePacket;
import org.cloudburstmc.protocol.bedrock.packet.AvailableEntityIdentifiersPacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.ChunkRadiusUpdatedPacket;
import org.cloudburstmc.protocol.bedrock.packet.GameRulesChangedPacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaBannerMessagePacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaDisconnectIdPacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaDisconnectStartPacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaEventFlatbufferPacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaGameplaySettingsPacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaGuestPlayerJoinRequestPacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaGuestPlayerJoinResponsePacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaInventoryDataPacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaItemAwardedNotificationPacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaItemParticlePacket;
import org.cloudburstmc.protocol.bedrock.packet.GenoaPersonaMobRequestPacket;
import org.cloudburstmc.protocol.bedrock.packet.InventoryTransactionPacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelChunkPacket;
import org.cloudburstmc.protocol.bedrock.packet.MobEquipmentPacket;
import org.cloudburstmc.protocol.bedrock.packet.NetworkChunkPublisherUpdatePacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayStatusPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetDifficultyPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetPlayerGameTypePacket;
import org.cloudburstmc.protocol.bedrock.packet.SetTimePacket;
import org.cloudburstmc.protocol.bedrock.packet.StartGamePacket;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import micheal65536.fountain.connector.PlayerConnectorPluginWrapper;
import micheal65536.fountain.connector.plugin.ConnectorPlugin;
import micheal65536.fountain.connector.plugin.DisconnectResponse;
import micheal65536.fountain.registry.EarthEntitiesRegistry;
import micheal65536.fountain.registry.JavaItems;
import micheal65536.fountain.utils.ChunkManager;
import micheal65536.fountain.utils.EffectManager;
import micheal65536.fountain.utils.EntityManager;
import micheal65536.fountain.utils.EntityTranslator;
import micheal65536.fountain.utils.FabricRegistryManager;
import micheal65536.fountain.utils.InventoryManager;
import micheal65536.fountain.utils.ItemTranslator;
import micheal65536.fountain.utils.entities.ItemJavaEntityInstance;
import micheal65536.fountain.utils.entities.LocalPlayerJavaEntityInstance;
import micheal65536.fountain.utils.entities.PersonaMobBedrockEntityInstance;
import micheal65536.fountain.utils.entities.RemotePlayerBedrockEntityInstance;
import micheal65536.fountain.utils.entities.RemotePlayerJavaEntityInstance;
import micheal65536.fountain.utils.LoginUtils;
import net.kyori.adventure.key.Key;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

public final class PlayerSession {
	private static final int MAX_NONEMPTY_CHUNK_RADIUS = 2;
	private static final int HARDCODED_CHUNK_RADIUS = 20;
	private static final Vector3i HARDCODED_CHUNK_CENTER = Vector3i.from(0, 128, 0);

	private static final int JAVA_MAIN_INVENTORY_OFFSET = 9;
	private static final int JAVA_HOTBAR_OFFSET = JAVA_MAIN_INVENTORY_OFFSET + 27;

	private final FabricRegistryManager fabricRegistryManager;
	private final InventoryManager inventoryManager;
	private final ChunkManager chunkManager;
	private final EntityManager entityManager;
	private final EffectManager effectManager;

	private final Thread tickThread;

	private final BedrockSession bedrock;
	private boolean bedrockDoDaylightCycle = true;
	private int bedrockSelectedHotbarSlot = 0;

	private final TcpClientSession java;
	private final HashMap<Integer, String> javaBiomes = new HashMap<>();
	private final HashMap<java.util.UUID, String> remotePlayerNames = new HashMap<>();
	private LocalPlayerJavaEntityInstance javaPlayerEntityInstance;

	private final PlayerConnectorPluginWrapper playerConnectorPluginWrapper;
	private final Consumer<PlayerSession> disconnectCallback;
	private boolean disconnected = false;
	private boolean disconnecting = false;
	private boolean connectorDisconnected = false;

	public boolean isDisconnecting() {
		return this.disconnecting || this.disconnected;
	}

	final ReentrantLock mutex = new ReentrantLock(true);

	public PlayerSession(@NotNull BedrockSession bedrockSession, @NotNull TcpClientSession javaSession, @NotNull PlayerConnectorPluginWrapper playerConnectorPluginWrapper, @NotNull Consumer<PlayerSession> disconnectCallback) {
		this.bedrock = bedrockSession;
		this.java = javaSession;
		this.playerConnectorPluginWrapper = playerConnectorPluginWrapper;
		this.disconnectCallback = disconnectCallback;

		this.fabricRegistryManager = new FabricRegistryManager(this, (MinecraftCodecHelper) this.java.getCodecHelper());
		this.inventoryManager = new InventoryManager(this, this.fabricRegistryManager, (MinecraftCodecHelper) this.java.getCodecHelper(), this.playerConnectorPluginWrapper);
		this.chunkManager = new ChunkManager(MAX_NONEMPTY_CHUNK_RADIUS, this, this.fabricRegistryManager);
		this.entityManager = new EntityManager(this);
		this.effectManager = new EffectManager(this);

		this.tickThread = new Thread(() -> {
			final long tickInterval = 50;
			long nextTickTime = System.nanoTime() / 1000000l + tickInterval;
			while (!Thread.interrupted()) {
				long sleepTime = nextTickTime - System.nanoTime() / 1000000l;
				if (sleepTime > 0) {
					try {
						Thread.sleep(sleepTime);
					} catch (InterruptedException exception) {
						break;
					}
				}

				this.tick();

				nextTickTime += tickInterval;
			}
		});
		this.tickThread.start();
	}

	public void disconnect(boolean fromServer) {
		if (this.disconnected) {
			return;
		}
		this.disconnected = true;

		this.tickThread.interrupt();
		while (this.tickThread.isAlive()) {
			try {
				this.tickThread.join();
			} catch (InterruptedException exception) {
				// empty
			}
		}

		boolean hasDied = this.javaPlayerEntityInstance != null && this.javaPlayerEntityInstance.getHealth() <= 0.0f;
		DisconnectResponse disconnectResponse = this.callConnectorDisconnectedOnce();

		if (this.bedrock.isConnected() && !this.disconnecting) {
			this.disconnecting = true;
			GenoaDisconnectStartPacket genoaDisconnectStartPacket = new GenoaDisconnectStartPacket();
			genoaDisconnectStartPacket.setDisconnectReason((byte) (hasDied ? 2 : (fromServer ? 0 : 3)));
			this.sendBedrockPacketImmediately(genoaDisconnectStartPacket);

			this.sendBedrockPacketImmediately(this.buildDisconnectIdPacket(disconnectResponse, hasDied));
		}

		this.java.disconnect("");

		this.disconnectCallback.accept(this);
	}

	public void onDisconnectRequest() {
		try {
			this.mutex.lock();

			LogManager.getLogger().info("Client disconnect request");
			this.initiateDisconnect((byte) 3, false);
		} finally {
			this.mutex.unlock();
		}
	}

	public void onServerDisconnected() {
		try {
			this.mutex.lock();

			if (this.disconnecting || this.disconnected) {
				this.disconnect(true);
				return;
			}

			boolean hasDied = this.javaPlayerEntityInstance != null && this.javaPlayerEntityInstance.getHealth() <= 0.0f;
			LogManager.getLogger().info("Server-initiated disconnect (hasDied={})", hasDied);
			this.initiateDisconnect((byte) (hasDied ? 2 : 0), hasDied);
		} finally {
			this.mutex.unlock();
		}
	}

	private void initiateDisconnect(byte reason, boolean hasDied) {
		if (this.disconnecting || this.disconnected) {
			return;
		}
		this.disconnecting = true;

		this.tickThread.interrupt();

		if (this.bedrock.isConnected()) {
			GenoaDisconnectStartPacket genoaDisconnectStartPacket = new GenoaDisconnectStartPacket();
			genoaDisconnectStartPacket.setDisconnectReason(reason);
			this.sendBedrockPacketImmediately(genoaDisconnectStartPacket);
		}

		DisconnectResponse disconnectResponse = this.callConnectorDisconnectedOnce();

		if (this.bedrock.isConnected()) {
			GenoaDisconnectIdPacket disconnectIdPacket = this.buildDisconnectIdPacket(disconnectResponse, hasDied || (disconnectResponse != null && disconnectResponse.hasDied));
			this.sendBedrockPacketImmediately(disconnectIdPacket);

			try {
				this.bedrock.getPeer().getChannel().eventLoop().schedule(() -> {
					try {
						this.mutex.lock();
						if (!this.disconnected) {
							LogManager.getLogger().warn("Client did not disconnect within timeout after GenoaDisconnectIdPacket; forcing disconnect");
							this.disconnect(false);
						}
					} finally {
						this.mutex.unlock();
					}
				}, 10, TimeUnit.SECONDS);
			} catch (Exception exception) {
				LogManager.getLogger().warn("Failed to schedule disconnect timeout on event loop", exception);
				this.disconnect(false);
			}
		} else {
			this.disconnect(reason != 3);
		}
	}

	@Nullable
	private DisconnectResponse callConnectorDisconnectedOnce() {
		if (this.connectorDisconnected) {
			return null;
		}
		this.connectorDisconnected = true;
		try {
			return this.playerConnectorPluginWrapper.onPlayerDisconnected(this.javaPlayerEntityInstance != null ? this.javaPlayerEntityInstance.getHealth() : 0.0f);
		} catch (ConnectorPlugin.ConnectorPluginException exception) {
			LogManager.getLogger().error("Connector plugin threw exception when handling player disconnect", exception);
			return null;
		}
	}

	@NotNull
	private GenoaDisconnectIdPacket buildDisconnectIdPacket(@Nullable DisconnectResponse response, boolean hasDied) {
		GenoaDisconnectIdPacket packet = new GenoaDisconnectIdPacket();
		if (response != null) {
			if (response.buildplatesStreamVersion != null) {
				packet.setBuildplatesStreamVersion(response.buildplatesStreamVersion);
			}
			if (response.challengesStreamVersion != null) {
				packet.setChallengesStreamVersion(response.challengesStreamVersion);
			}
			if (response.profilesStreamVersion != null) {
				packet.setProfilesStreamVersion(response.profilesStreamVersion);
			}
			if (response.craftingStreamVersion != null) {
				packet.setCraftingStreamVersion(response.craftingStreamVersion);
			}
			if (response.inventoryStreamVersion != null) {
				packet.setInventoryStreamVersion(response.inventoryStreamVersion);
			}
			if (response.smeltingStreamVersion != null) {
				packet.setSmeltingStreamVersion(response.smeltingStreamVersion);
			}
			if (response.tokensStreamVersion != null) {
				packet.setTokensStreamVersion(response.tokensStreamVersion);
			}
			for (DisconnectResponse.RewardSummaryItem item : response.rewardSummary) {
				packet.getRewardSummary().add(new GenoaRewardSummaryItem(item.type(), item.amount(), item.itemUuid()));
			}
			response.collectedItems.forEach((uuid, count) -> packet.getRewardedItems().add(new GenoaRewardedItem(uuid, count)));
			for (DisconnectResponse.ChestRewardItem chestItem : response.adventureChestRewards) {
				packet.getBlockDropRewards().add(new GenoaBlockDropReward(chestItem.itemUuid(), chestItem.count()));
			}
			packet.setAdventureChestRarity(response.adventureChestRarity);
			packet.getRewardedTokens().addAll(response.rewardedTokens);
			packet.getBrokenBlocks().addAll(response.brokenBlocks);
			// true = exited cleanly / completed, false = premature exit or died.
			packet.setHasDied(!(hasDied || response.hasDied));
			packet.setMobsKilledXp(response.mobsKilledXp);
			packet.setBoostBonusXp(response.boostBonusXp);
		} else {
			packet.setAdventureChestRarity(6);
			packet.setHasDied(!hasDied);
			packet.setMobsKilledXp(0);
			packet.setBoostBonusXp(0);
		}
		return packet;
	}

	public void onJavaItemAwarded(byte[] data) {
		ByteBuf buf = Unpooled.wrappedBuffer(data);
		try {
			MinecraftCodecHelper helper = (MinecraftCodecHelper) this.java.getCodecHelper();
			GenoaItemAwardedNotificationPacket packet = new GenoaItemAwardedNotificationPacket();
			packet.setTitle(helper.readString(buf));
			packet.setIconPath(helper.readString(buf));
			packet.setSoundEvent(helper.readString(buf));
			int count = helper.readVarInt(buf);
			for (int i = 0; i < count; i++) {
				int rewardType = helper.readVarInt(buf);
				int amount = buf.readInt();
				long msb = buf.readLong();
				long lsb = buf.readLong();
				packet.getRewards().add(new GenoaItemAwardedNotification(rewardType, amount, new java.util.UUID(msb, lsb)));
			}
			this.sendBedrockPacket(packet);
		} catch (Exception e) {
			LogManager.getLogger().warn("Failed to decode solace:item_awarded payload", e);
		} finally {
			buf.release();
		}
	}

	public void onJavaBannerMessage(byte[] data) {
		ByteBuf buf = Unpooled.wrappedBuffer(data);
		try {
			MinecraftCodecHelper helper = (MinecraftCodecHelper) this.java.getCodecHelper();
			GenoaBannerMessagePacket packet = new GenoaBannerMessagePacket();
			packet.setMessage(helper.readString(buf));
			int paramCount = helper.readVarInt(buf);
			for (int i = 0; i < paramCount; i++) {
				packet.getParameters().add(helper.readString(buf));
			}
			int uiStateCount = helper.readVarInt(buf);
			for (int i = 0; i < uiStateCount; i++) {
				packet.getUiStates().add(buf.readInt());
			}
			packet.setBannerType(buf.readInt());
			packet.setBannerPriority(buf.readInt());
			packet.setBannerStyle(buf.readInt());
			packet.setDuration(buf.readFloat());
			this.sendBedrockPacket(packet);
		} catch (Exception e) {
			LogManager.getLogger().warn("Failed to decode solace:banner_message payload", e);
		} finally {
			buf.release();
		}
	}

	public void onJavaMultiplayerUpdate(byte[] data) {
		ByteBuf buf = Unpooled.wrappedBuffer(data);
		try {
			boolean multiplePlayersOnline = buf.readBoolean();
			long localBedrockId = this.javaPlayerEntityInstance != null && this.javaPlayerEntityInstance.bedrockEntityInstance != null
					? this.javaPlayerEntityInstance.bedrockEntityInstance.getInstanceId()
					: 0L;
			long ownerRuntimeId = localBedrockId;
			if (multiplePlayersOnline) {
				long javaOwnerId = buf.readLong();
				if (this.javaPlayerEntityInstance != null && this.javaPlayerEntityInstance.getInstanceId() == (int) javaOwnerId) {
					ownerRuntimeId = localBedrockId;
				} else {
					EntityManager.JavaEntityInstance ownerEntity = this.entityManager.getJavaEntity((int) javaOwnerId);
					if (ownerEntity instanceof micheal65536.fountain.utils.entities.BaseJavaEntityInstanceWithSingleBedrockEntityInstance<?> single && single.getBedrockEntityInstance() != null) {
						ownerRuntimeId = single.getBedrockEntityInstance().getInstanceId();
					} else {
						ownerRuntimeId = localBedrockId;
					}
				}
			}
			GenoaGameplaySettingsPacket packet = new GenoaGameplaySettingsPacket();
			packet.setMultiplePlayersOnline(multiplePlayersOnline);
			packet.setOwnerRuntimeId(ownerRuntimeId);
			this.sendBedrockPacket(packet);
		} catch (Exception e) {
			LogManager.getLogger().warn("Failed to decode solace:multiplayer_update payload", e);
		} finally {
			buf.release();
		}
	}

	public void onJavaGuestJoinRequest(byte[] data) {
		ByteBuf buf = Unpooled.wrappedBuffer(data);
		try {
			MinecraftCodecHelper helper = (MinecraftCodecHelper) this.java.getCodecHelper();
			String guestPlayerId = helper.readString(buf);
			String guestName = helper.readString(buf);
			LoginUtils.LoginInfo info = SessionsManager.getActiveLoginInfo(guestPlayerId);
			if (info != null) {
				guestName = info.username;
			}
			GenoaGuestPlayerJoinRequestPacket packet = new GenoaGuestPlayerJoinRequestPacket();
			packet.setGuestPlayerId(guestPlayerId);
			packet.setHasGuestName(guestName != null && !guestName.isEmpty());
			packet.setGuestName(guestName != null ? guestName : "");
			this.sendBedrockPacket(packet);
		} catch (Exception e) {
			LogManager.getLogger().warn("Failed to decode solace:guest_join_request payload", e);
		} finally {
			buf.release();
		}
	}

	public void onGenoaGuestJoinResponse(@NotNull GenoaGuestPlayerJoinResponsePacket packet) {
		String guestPlayerId = packet.getGuestPlayerId() != null ? packet.getGuestPlayerId() : "";
		boolean allowed = packet.isAllowed();
		ByteBuf byteBuf = ByteBufAllocator.DEFAULT.buffer();
		try {
			MinecraftCodecHelper helper = (MinecraftCodecHelper) this.java.getCodecHelper();
			helper.writeString(byteBuf, guestPlayerId);
			byteBuf.writeBoolean(allowed);
			byte[] data = new byte[byteBuf.readableBytes()];
			byteBuf.readBytes(data);
			this.sendJavaPacket(new ServerboundCustomPayloadPacket(Key.key("solace", "guest_join_response"), data));
		} finally {
			byteBuf.release();
		}
	}

	public void onJavaPlayerInfoUpdate(@NotNull ClientboundPlayerInfoUpdatePacket packet) {
		if (packet.getEntries() == null) {
			return;
		}
		for (PlayerListEntry entry : packet.getEntries()) {
			if (entry != null && entry.getProfileId() != null && entry.getProfile() != null && entry.getProfile().getName() != null) {
				this.remotePlayerNames.put(entry.getProfileId(), entry.getProfile().getName());
			}
		}
	}

	public void onJavaPlayerInfoRemove(@NotNull ClientboundPlayerInfoRemovePacket packet) {
		if (packet.getProfileIds() == null) {
			return;
		}
		for (java.util.UUID id : packet.getProfileIds()) {
			this.remotePlayerNames.remove(id);
		}
	}

	private void tick() {
		if (this.disconnecting || this.disconnected) {
			return;
		}
		this.chunkManager.tick();
	}

	public void onJavaLogin(@NotNull ClientboundLoginPacket clientboundLoginPacket) {
		int javaPlayerEntityId = clientboundLoginPacket.getEntityId();
		this.javaPlayerEntityInstance = this.entityManager.registerLocalPlayerEntity(javaPlayerEntityId, this::handlePlayerDead);

		PlayStatusPacket playStatusPacket = new PlayStatusPacket();
		playStatusPacket.setStatus(PlayStatusPacket.Status.LOGIN_SUCCESS);
		this.sendBedrockPacket(playStatusPacket);

		StartGamePacket startGamePacket = new StartGamePacket();
		startGamePacket.getGamerules().add(new GameRuleData<>("dodaylightcycle", false));
		startGamePacket.setUniqueEntityId(this.javaPlayerEntityInstance.bedrockEntityInstance.getInstanceId());
		startGamePacket.setRuntimeEntityId(this.javaPlayerEntityInstance.bedrockEntityInstance.getInstanceId());
		startGamePacket.setPlayerGameType(GameType.valueOf(clientboundLoginPacket.getCommonPlayerSpawnInfo().getGameMode().name()));
		startGamePacket.setPlayerPosition(Vector3f.from(0.0f, 69.0f, 0.0f));
		startGamePacket.setRotation(Vector2f.from(1.0f, 1.0f));
		startGamePacket.setSeed(0);
		startGamePacket.setDimensionId(0);
		startGamePacket.setGeneratorId(1);
		startGamePacket.setLevelGameType(GameType.valueOf(clientboundLoginPacket.getCommonPlayerSpawnInfo().getGameMode().name()));
		startGamePacket.setDifficulty(1);
		startGamePacket.setDefaultSpawn(Vector3i.ZERO);
		startGamePacket.setAchievementsDisabled(true);
		startGamePacket.setDayCycleStopTime(6000);
		startGamePacket.setEduEditionOffers(0);
		startGamePacket.setEduFeaturesEnabled(false);
		startGamePacket.setRainLevel(0.0f);
		startGamePacket.setLightningLevel(0.0f);
		startGamePacket.setPlatformLockedContentConfirmed(false);
		startGamePacket.setMultiplayerGame(true);
		startGamePacket.setBroadcastingToLan(true);
		startGamePacket.setXblBroadcastMode(GamePublishSetting.PUBLIC);
		startGamePacket.setPlatformBroadcastMode(GamePublishSetting.PUBLIC);
		startGamePacket.setCommandsEnabled(true);
		startGamePacket.setTexturePacksRequired(false);
		startGamePacket.setBonusChestEnabled(false);
		startGamePacket.setStartingWithMap(false);
		startGamePacket.setTrustingPlayers(true);
		startGamePacket.setDefaultPlayerPermission(PlayerPermission.MEMBER);
		startGamePacket.setServerChunkTickRange(clientboundLoginPacket.getSimulationDistance());
		startGamePacket.setBehaviorPackLocked(false);
		startGamePacket.setResourcePackLocked(false);
		startGamePacket.setFromWorldTemplate(false);
		startGamePacket.setUsingMsaGamertagsOnly(false);
		startGamePacket.setFromWorldTemplate(false);
		startGamePacket.setWorldTemplateOptionLocked(false);
		startGamePacket.setLevelId("");
		startGamePacket.setLevelName("");
		startGamePacket.setPremiumWorldTemplateId("");
		startGamePacket.setTrial(false);
		startGamePacket.setCurrentTick(0); // TODO
		startGamePacket.setEnchantmentSeed(0);
		startGamePacket.setMultiplayerCorrelationId("");
		this.sendBedrockPacket(startGamePacket);

		GenoaGameplaySettingsPacket genoaGameplaySettingsPacket = new GenoaGameplaySettingsPacket();
		genoaGameplaySettingsPacket.setMultiplePlayersOnline(false);
		genoaGameplaySettingsPacket.setOwnerRuntimeId(this.javaPlayerEntityInstance.bedrockEntityInstance.getInstanceId());
		this.sendBedrockPacket(genoaGameplaySettingsPacket);

		AvailableEntityIdentifiersPacket availableEntityIdentifiersPacket = new AvailableEntityIdentifiersPacket();
		availableEntityIdentifiersPacket.setIdentifiers(NbtMap.builder().putList("idlist", NbtType.COMPOUND, Arrays.stream(EarthEntitiesRegistry.getEntities()).map(entityInfo -> NbtMap.builder().putInt("rid", entityInfo.rid).putString("id", entityInfo.id).putString("bid", entityInfo.bid).putBoolean("summonable", entityInfo.summonable).putBoolean("hasspawnegg", entityInfo.hasSpawnEgg).putBoolean("experimental", false).build()).toList()).build());
		this.sendBedrockPacket(availableEntityIdentifiersPacket);

		playStatusPacket = new PlayStatusPacket();
		playStatusPacket.setStatus(PlayStatusPacket.Status.PLAYER_SPAWN);
		this.sendBedrockPacket(playStatusPacket);

		ChunkRadiusUpdatedPacket chunkRadiusUpdatedPacket = new ChunkRadiusUpdatedPacket();
		chunkRadiusUpdatedPacket.setRadius(HARDCODED_CHUNK_RADIUS);
		this.sendBedrockPacket(chunkRadiusUpdatedPacket);

		NetworkChunkPublisherUpdatePacket networkChunkPublisherUpdatePacket = new NetworkChunkPublisherUpdatePacket();
		networkChunkPublisherUpdatePacket.setPosition(HARDCODED_CHUNK_CENTER);
		networkChunkPublisherUpdatePacket.setRadius(HARDCODED_CHUNK_RADIUS * 16);
		this.sendBedrockPacket(networkChunkPublisherUpdatePacket);

		for (int chunkX = -HARDCODED_CHUNK_RADIUS; chunkX < HARDCODED_CHUNK_RADIUS; chunkX++) {
			for (int chunkZ = -HARDCODED_CHUNK_RADIUS; chunkZ < HARDCODED_CHUNK_RADIUS; chunkZ++) {
				LevelChunkPacket levelChunkPacket = new LevelChunkPacket();
				levelChunkPacket.setChunkX(chunkX);
				levelChunkPacket.setChunkZ(chunkZ);
				levelChunkPacket.setData(Unpooled.wrappedBuffer(new byte[0]));
				this.sendBedrockPacket(levelChunkPacket);
			}
		}

		ServerboundClientInformationPacket serverboundClientInformationPacket = new ServerboundClientInformationPacket("en_GB", HARDCODED_CHUNK_RADIUS, ChatVisibility.FULL, true, Arrays.asList(SkinPart.values()), HandPreference.RIGHT_HAND, false, true);
		this.sendJavaPacket(serverboundClientInformationPacket);

		ByteBuf byteBuf = ByteBufAllocator.DEFAULT.buffer();
		byteBuf.writeBoolean(true);
		byte[] data = new byte[byteBuf.readableBytes()];
		byteBuf.readBytes(data);
		ServerboundCustomPayloadPacket serverboundCustomPayloadPacket = new ServerboundCustomPayloadPacket(Key.key("fountain", "earth_mode"), data);
		this.sendJavaPacket(serverboundCustomPayloadPacket);

		this.inventoryManager.initialiseServerInventory();

		ServerboundSetCarriedItemPacket serverboundSetCarriedItemPacket = new ServerboundSetCarriedItemPacket(this.bedrockSelectedHotbarSlot);
		this.sendJavaPacket(serverboundSetCarriedItemPacket);
	}

	public void onJavaChannelRegister(@NotNull String channel) {
		if (channel.equals("fabric:registry/sync/complete")) {
			this.fabricRegistryManager.enableRegistrySyncChannel();
		}
	}

	public void updateTime(long javaTime) {
		int bedrockTime = (int) (Math.abs(javaTime) % (24000 * 8));
		boolean doDaylightCycle = javaTime >= 0;

		if (doDaylightCycle != this.bedrockDoDaylightCycle) {
			GameRulesChangedPacket gameRulesChangedPacket = new GameRulesChangedPacket();
			gameRulesChangedPacket.getGameRules().add(new GameRuleData<>("dodaylightcycle", doDaylightCycle));
			this.sendBedrockPacket(gameRulesChangedPacket);

			this.bedrockDoDaylightCycle = doDaylightCycle;
		}

		SetTimePacket setTimePacket = new SetTimePacket();
		setTimePacket.setTime(bedrockTime);
		this.sendBedrockPacket(setTimePacket);
	}

	public void onJavaDifficultyChanged(@NotNull Difficulty difficulty) {
		SetDifficultyPacket setDifficultyPacket = new SetDifficultyPacket();
		setDifficultyPacket.setDifficulty(difficulty.ordinal());
		this.sendBedrockPacket(setDifficultyPacket);
	}

	public void onJavaGameModeChanged(@NotNull GameMode gameMode) {
		SetPlayerGameTypePacket setPlayerGameTypePacket = new SetPlayerGameTypePacket();
		setPlayerGameTypePacket.setGamemode(GameType.valueOf(gameMode.name()).ordinal());
		this.sendBedrockPacket(setPlayerGameTypePacket);
	}

	public void loadJavaBiomes(List<RegistryEntry> biomesList) {
		this.javaBiomes.clear();
		for (int i = 0; i < biomesList.size(); i++) {
			RegistryEntry entry = biomesList.get(i);
			int id = i;
			String name = entry.getId().asString();
			this.javaBiomes.put(id, name);
		}
	}

	public void handleFabricRegistrySyncData(byte[] data) {
		this.fabricRegistryManager.handleRegistrySyncData(data);
	}

	public void onJavaLevelChunk(@NotNull ClientboundLevelChunkWithLightPacket clientboundLevelChunkWithLightPacket) {
		this.chunkManager.onJavaLevelChunk(clientboundLevelChunkWithLightPacket, this.javaBiomes, (MinecraftCodecHelper) this.java.getCodecHelper());
	}

	public void onJavaBlockUpdate(@NotNull BlockChangeEntry blockChangeEntry) {
		this.chunkManager.onJavaBlockUpdate(blockChangeEntry);
	}

	public void onJavaBlockDestruction(@NotNull ClientboundBlockDestructionPacket packet) {
		this.chunkManager.onJavaBlockDestruction(packet);
	}

	public void onJavaBlockEntityUpdate(@NotNull ClientboundBlockEntityDataPacket clientboundBlockEntityDataPacket) {
		this.chunkManager.onJavaBlockEntityUpdate(clientboundBlockEntityDataPacket);
	}

	public void onJavaBlockEvent(@NotNull ClientboundBlockEventPacket clientboundBlockEventPacket) {
		this.chunkManager.onJavaBlockEvent(clientboundBlockEventPacket);
	}

	public void onJavaEntityAdd(@NotNull ClientboundAddEntityCustomPacket clientboundAddEntityPacket) {
		EntityManager.JavaEntityInstance entityInstance;
		if (clientboundAddEntityPacket.getType() == EntityType.PLAYER) {
			if (this.javaPlayerEntityInstance != null && clientboundAddEntityPacket.getEntityId() == this.javaPlayerEntityInstance.getInstanceId()) {
				return;
			}
			UUID playerUuid = clientboundAddEntityPacket.getUuid();
			String javaName = playerUuid != null ? this.remotePlayerNames.get(playerUuid) : null;
			LoginUtils.LoginInfo info = null;
			if (javaName != null) {
				info = SessionsManager.getActiveLoginInfo(javaName);
			}
			if (info == null && playerUuid != null) {
				info = SessionsManager.getActiveLoginInfo(playerUuid.toString());
			}
			UUID bedrockUuid = playerUuid != null ? playerUuid : UUID.randomUUID();
			String username = info != null ? info.username : (javaName != null ? javaName : "Player");
			String xuid = info != null ? info.xuid : "";
			org.cloudburstmc.protocol.bedrock.data.skin.SerializedSkin skin = info != null ? info.skin : LoginUtils.createDefaultSkin();
			entityInstance = new RemotePlayerJavaEntityInstance(new RemotePlayerBedrockEntityInstance(bedrockUuid, username, xuid, skin));
		} else if (clientboundAddEntityPacket.getType() != null) {
			entityInstance = EntityTranslator.createEntityInstance(clientboundAddEntityPacket.getType(), clientboundAddEntityPacket.getData(), this.fabricRegistryManager);
			if (entityInstance == null) {
				LogManager.getLogger().warn("Ignoring Java entity with type {}", clientboundAddEntityPacket.getType().name());
				return;
			}
		} else {
			String name = this.fabricRegistryManager.getEntityName(clientboundAddEntityPacket.typeId);
			if (name == null) {
				LogManager.getLogger().warn("Add entity packet with unknown type ID");
				return;
			}
			entityInstance = EntityTranslator.createEntityInstance(name, clientboundAddEntityPacket.getData(), this.fabricRegistryManager);
			if (entityInstance == null) {
				LogManager.getLogger().warn("Ignoring Java entity with type {}", name);
				return;
			}
		}

		entityInstance.setInitialPosition(Vector3f.from(clientboundAddEntityPacket.getX(), clientboundAddEntityPacket.getY(), clientboundAddEntityPacket.getZ()), Vector3f.from(clientboundAddEntityPacket.getMotionX(), clientboundAddEntityPacket.getMotionY(), clientboundAddEntityPacket.getMotionZ()), true, clientboundAddEntityPacket.getYaw(), clientboundAddEntityPacket.getPitch(), clientboundAddEntityPacket.getHeadYaw());
		this.entityManager.registerJavaEntity(clientboundAddEntityPacket.getEntityId(), entityInstance);
	}

	public void onJavaEntityRemove(int javaEntityInstanceId) {
		if (javaEntityInstanceId == this.javaPlayerEntityInstance.getInstanceId()) {
			LogManager.getLogger().debug("Ignoring entity remove for local player entity");
			return;
		}
		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(javaEntityInstanceId);
		if (entityInstance != null) {
			entityInstance.remove();
		}
	}

	public void onJavaEntityMove(int javaEntityInstanceId, @Nullable Vector3f pos, @Nullable Vector2f rot, boolean onGround, boolean relative) {
		if (javaEntityInstanceId == this.javaPlayerEntityInstance.getInstanceId()) {
			LogManager.getLogger().debug("Ignoring entity move for local player entity");
			return;
		}
		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(javaEntityInstanceId);
		if (entityInstance != null) {
			Vector3f newPos;
			if (pos != null) {
				newPos = relative ? entityInstance.getPos().add(pos) : pos;
			} else {
				newPos = entityInstance.getPos();
			}

			float newYaw;
			float newPitch;
			if (rot != null) {
				newYaw = rot.getY();
				newPitch = rot.getX();
			} else {
				newYaw = entityInstance.getYaw();
				newPitch = entityInstance.getPitch();
			}

			entityInstance.setPosition(newPos, onGround, newYaw, newPitch);
		}
	}

	public void onJavaEntitySetVelocity(int javaEntityInstanceId, @NotNull Vector3f velocity) {
		if (javaEntityInstanceId == this.javaPlayerEntityInstance.getInstanceId()) {
			LogManager.getLogger().debug("Ignoring entity set velocity for local player entity");
			return;
		}
		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(javaEntityInstanceId);
		if (entityInstance != null) {
			entityInstance.setVelocity(velocity);
		}
	}

	public void onJavaEntityRotateHead(int javaEntityInstanceId, float headYaw) {
		if (javaEntityInstanceId == this.javaPlayerEntityInstance.getInstanceId()) {
			LogManager.getLogger().debug("Ignoring entity rotate head for local player entity");
			return;
		}
		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(javaEntityInstanceId);
		if (entityInstance != null) {
			entityInstance.setHeadYaw(headYaw);
		}
	}

	public void onJavaEntitySetEquipment(int javaEntityInstanceId, Equipment[] equipments) {
		if (javaEntityInstanceId == this.javaPlayerEntityInstance.getInstanceId()) {
			LogManager.getLogger().debug("Ignoring entity set equipment for local player entity");
			return;
		}
		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(javaEntityInstanceId);
		if (entityInstance != null) {
			ItemData handMain = entityInstance.getHandMain();
			ItemData handSecondary = entityInstance.getHandSecondary();
			ItemData armorHead = entityInstance.getArmorHead();
			ItemData armorChest = entityInstance.getArmorChest();
			ItemData armorLegs = entityInstance.getArmorLegs();
			ItemData armorFeet = entityInstance.getArmorFeet();
			for (Equipment equipment : equipments) {
				ItemData itemData = ItemTranslator.translateJavaToBedrock(equipment.getItem(), this.fabricRegistryManager);
				switch (equipment.getSlot()) {
				case MAIN_HAND -> handMain = itemData;
				case OFF_HAND -> handSecondary = itemData;
				case HELMET -> armorHead = itemData;
				case CHESTPLATE -> armorChest = itemData;
				case LEGGINGS -> armorLegs = itemData;
				case BOOTS -> armorFeet = itemData;
				case BODY -> {
				}
				}
			}
			entityInstance.setEquipment(handMain, handSecondary, armorHead, armorChest, armorLegs, armorFeet);
		}
	}

	public void onJavaEntityUpdateData(int javaEntityInstanceId, @NotNull EntityMetadata<?, ?>[] entityMetadata) {
		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(javaEntityInstanceId);
		if (entityInstance != null) {
			entityInstance.metadataChanged(Arrays.copyOf(entityMetadata, entityMetadata.length));
		}
	}

	public void onJavaEntityUpdateAttributes(int javaEntityInstanceId, @NotNull List<Attribute> attributes) {
		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(javaEntityInstanceId);
		if (entityInstance != null) {
			entityInstance.attributesChanged(attributes.toArray(new Attribute[0]));
		}
	}

	public void onJavaEntityHurt(int javaEntityInstanceId) {
		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(javaEntityInstanceId);
		if (entityInstance != null) {
			entityInstance.hurt();
		}
	}

	@NotNull
	public static GenoaEventFlatbufferPacket buildCatalogEventPacket(int eventType, @NotNull String catalogUuid) {
		byte[] uuidBytes = catalogUuid.getBytes(StandardCharsets.UTF_8);
		int payloadLen = 44 + uuidBytes.length + 1;
		ByteBuffer buf = ByteBuffer.allocate(13 + payloadLen).order(ByteOrder.LITTLE_ENDIAN);
		// GenoaEventFlatbuffer frame header (13 bytes)
		buf.put((byte) 0);        // magic
		buf.putInt(eventType);    // 0 = BlockDestroyed, 2 = ItemConsumed, 8 = MobKilled
		buf.putInt(payloadLen);   // flatbuffer payload length
		buf.putShort((short) 1);  // versionMajor = 1
		buf.putShort((short) 0);  // versionMinor = 0
		// FlatBuffer payload (p = 0)
		buf.putInt(16);           // p+0: root table offset -> p+16
		// vtable_root at p+4 (12 bytes incl. 2-byte alignment pad)
		buf.putShort((short) 10); // p+4: vtable_size
		buf.putShort((short) 8);  // p+6: table_size
		buf.putShort((short) 0);  // p+8: field 0 absent
		buf.putShort((short) 0);  // p+10: field 1 absent
		buf.putShort((short) 4);  // p+12: field 2 at root+4
		buf.putShort((short) 0);  // p+14: alignment padding
		// root_table at p+16 (8 bytes)
		buf.putInt(12);           // p+16: soffset to vtable_root (16 - 12 = 4)
		buf.putInt(12);           // p+20: uoffset to sub_table (20 + 12 = 32)
		// vtable_sub at p+24 (8 bytes)
		buf.putShort((short) 8);  // p+24: vtable_size
		buf.putShort((short) 8);  // p+26: table_size
		buf.putShort((short) 0);  // p+28: field 0 absent
		buf.putShort((short) 4);  // p+30: field 1 (catalog UUID string) at sub+4
		// sub_table at p+32 (8 bytes)
		buf.putInt(8);            // p+32: soffset to vtable_sub (32 - 8 = 24)
		buf.putInt(4);            // p+36: uoffset to string (36 + 4 = 40)
		// FlatBuffer string at p+40
		buf.putInt(uuidBytes.length);
		buf.put(uuidBytes);
		buf.put((byte) 0);

		GenoaEventFlatbufferPacket eventPacket = new GenoaEventFlatbufferPacket();
		eventPacket.setData(buf.array());
		return eventPacket;
	}

	public void onJavaEntityEvent(int javaEntityInstanceId, @NotNull EntityEvent entityEvent) {
		if (javaEntityInstanceId == this.javaPlayerEntityInstance.getInstanceId() && entityEvent == EntityEvent.PLAYER_FINISH_USING_ITEM) {
			String itemUuid = this.inventoryManager.getHotbarItemUuid(this.bedrockSelectedHotbarSlot);
			if (itemUuid != null) {
				this.sendBedrockPacket(buildCatalogEventPacket(2, itemUuid));
				LogManager.getLogger().debug("Sent ItemConsumedEvent flatbuffer for {}", itemUuid);
			}
			return;
		}
		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(javaEntityInstanceId);
		if (entityInstance != null) {
			if (!entityInstance.handleEvent(entityEvent)) {
				LogManager.getLogger().debug("Entity event with type {} ignored by entity ID {}", entityEvent.name(), javaEntityInstanceId);
			}
		}
	}

	public void onJavaEntityAnimation(int javaEntityInstanceId, @NotNull Animation animation) {
		if (javaEntityInstanceId == this.javaPlayerEntityInstance.getInstanceId()) {
			LogManager.getLogger().debug("Ignoring entity animation for local player entity");
			return;
		}
		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(javaEntityInstanceId);
		if (entityInstance != null) {
			if (!entityInstance.handleAnimation(animation)) {
				LogManager.getLogger().debug("Entity animation with type {} ignored by entity ID {}", animation.name(), javaEntityInstanceId);
			}
		}
	}

	public void onJavaEntitySetPassengers(int parentJavaEntityInstanceId, int[] passengerJavaEntityInstanceIds) {
		if (parentJavaEntityInstanceId == this.javaPlayerEntityInstance.getInstanceId()) {
			LogManager.getLogger().debug("Ignoring entity set passengers for local player entity");
			return;
		}

		EntityManager.JavaEntityInstance[] passengerEntityInstances = Arrays.stream(passengerJavaEntityInstanceIds).mapToObj(entityId -> {
			if (entityId == this.javaPlayerEntityInstance.getInstanceId()) {
				LogManager.getLogger().debug("Ignoring entity set passengers for local player entity");
				return null;
			} else {
				return this.entityManager.getJavaEntity(entityId);
			}
		}).filter(entityInstance -> entityInstance != null).toArray(EntityManager.JavaEntityInstance[]::new);

		EntityManager.JavaEntityInstance entityInstance = this.entityManager.getJavaEntity(parentJavaEntityInstanceId);
		if (entityInstance != null) {
			entityInstance.setPassengers(passengerEntityInstances);
		}
	}

	public void onJavaEntityTaken(@NotNull ClientboundTakeItemEntityPacket clientboundTakeItemEntityPacket) {
		int collectorJavaEntityId = clientboundTakeItemEntityPacket.getCollectorEntityId();
		int collectedJavaEntityId = clientboundTakeItemEntityPacket.getCollectedEntityId();
		EntityManager.JavaEntityInstance collectedJavaEntityInstance = this.entityManager.getJavaEntity(collectedJavaEntityId);
		if (collectedJavaEntityInstance == null) {
			LogManager.getLogger().warn("Server sent entity taken for entity that does not exist");
			return;
		}
		if (!(collectedJavaEntityInstance instanceof ItemJavaEntityInstance)) {
			LogManager.getLogger().debug("Ignoring entity taken for non-item entity");
			return;
		}
		if (collectorJavaEntityId == this.javaPlayerEntityInstance.getInstanceId()) // TODO: handle items taken by other
																					// players
		{
			ItemData item = ((ItemJavaEntityInstance) collectedJavaEntityInstance).getItem();
			if (item != null) {
				this.sendItemParticle(item.getDefinition().getRuntimeId(), item.getDamage(), collectedJavaEntityInstance.getPos(), this.javaPlayerEntityInstance.bedrockEntityInstance.getInstanceId());
			}
		} else {
			LogManager.getLogger().debug("Ignoring entity taken by non-player entity");
		}
	}

	public void onJavaLevelEvent(@NotNull Vector3i position, @NotNull LevelEvent event, @NotNull LevelEventData eventData) {
		if (!this.effectManager.handleLevelEvent(position, event, eventData)) {
			LogManager.getLogger().debug("Unhandled level event {}", event instanceof LevelEventType ? ((LevelEventType) event).name() : event.getId());
		}
	}

	public void onJavaParticleEvent(@NotNull Particle particle, @NotNull Vector3f position, @NotNull Vector4f offset, int amount, boolean longDistance) {
		if (!this.effectManager.handleParticleEvent(particle, position, offset, amount, longDistance)) {
			LogManager.getLogger().debug("Unhandled particle event {}", particle.getType().name());
		}
	}

	public void onJavaSoundEvent(@NotNull Sound sound, @NotNull Vector3f position, float pitch, float volume) {
		if (!this.effectManager.handleSoundEvent(sound, position, pitch, volume)) {
			LogManager.getLogger().debug("Unhandled sound event {}", sound.getName());
		}
	}

	public void clientPlayerAnimation(@NotNull AnimatePacket animatePacket) {
		if (animatePacket.getRuntimeEntityId() != this.javaPlayerEntityInstance.bedrockEntityInstance.getInstanceId()) {
			LogManager.getLogger().warn("Unrecognised client AnimatePacket (entity ID does not match player)");
			return;
		}

		if (animatePacket.getAction() == AnimatePacket.Action.SWING_ARM) {
			// TODO: breaks attack cooldown
			LogManager.getLogger().debug("Ignoring SWING_ARM AnimatePacket because it breaks the attack cooldown");
			// this.sendJavaPacket(new ServerboundSwingPacket(Hand.MAIN_HAND));
		} else {
			LogManager.getLogger().debug("Ignoring AnimatePacket with action {}", animatePacket.getAction().name());
		}
	}

	private void handlePlayerDead() {
		boolean respawn;
		try {
			respawn = this.playerConnectorPluginWrapper.onPlayerDead();
		} catch (ConnectorPlugin.ConnectorPluginException exception) {
			LogManager.getLogger().error("Connector plugin threw exception when handling player dead", exception);
			respawn = false;
		}

		if (respawn) {
			ServerboundClientCommandPacket serverboundClientCommandPacket = new ServerboundClientCommandPacket(ClientCommand.RESPAWN);
			this.sendJavaPacket(serverboundClientCommandPacket);

			// TODO: immediately move the player back to the last client-sent position
			// rather than waiting for the client to send the next position update
		} else {
			this.initiateDisconnect((byte) 2, true);
		}
	}

	public void playerInteraction(@NotNull InventoryTransactionPacket packet) {
		if (packet.getTransactionType() == InventoryTransactionType.ITEM_USE) {
			if (packet.getActionType() == 0) // place/use item on block
			{
				int blockFace = packet.getBlockFace();
				if (blockFace < 0 || blockFace >= Direction.VALUES.length) {
					return;
				}
				ServerboundUseItemOnPacket serverboundUseItemOnPacket = new ServerboundUseItemOnPacket(packet.getBlockPosition(), Direction.VALUES[blockFace], Hand.MAIN_HAND, packet.getClickPosition().getX(), packet.getClickPosition().getY(), packet.getClickPosition().getZ(), false, 0);
				this.sendJavaPacket(serverboundUseItemOnPacket);
			} else if (packet.getActionType() == 1) // use item
			{
				ServerboundUseItemPacket serverboundUseItemPacket = new ServerboundUseItemPacket(Hand.MAIN_HAND, 0);
				this.sendJavaPacket(serverboundUseItemPacket);
			} else if (packet.getActionType() == 2) // dig
			{
				int blockFace = packet.getBlockFace();
				if (blockFace < 0 || blockFace >= Direction.VALUES.length) {
					return;
				}
				this.chunkManager.onPlayerStartBreaking(packet.getBlockPosition());
				ServerboundPlayerActionPacket serverboundPlayerActionPacket = new ServerboundPlayerActionPacket(PlayerAction.START_DIGGING, packet.getBlockPosition(), Direction.VALUES[blockFace], 0);
				this.sendJavaPacket(serverboundPlayerActionPacket);
			}
		} else if (packet.getTransactionType() == InventoryTransactionType.ITEM_USE_ON_ENTITY) {
			EntityManager.BedrockEntityInstance entityInstance = this.entityManager.getBedrockEntity(packet.getRuntimeEntityId());
			if (entityInstance == null) {
				LogManager.getLogger().warn("Client tried to interact with entity ID {} that does not exist", packet.getRuntimeEntityId());
				return;
			}
			if (packet.getActionType() == 0) // use item
			{
				entityInstance.onInteract();
			} else if (packet.getActionType() == 1) // attack
			{
				entityInstance.onAttack();
			}
		}
	}

	public void playerBreakBlock(@NotNull Vector3i position, int face) {
		if (face < 0 || face >= Direction.VALUES.length) {
			return;
		}
		this.chunkManager.onPlayerStartBreaking(position);
		ServerboundPlayerActionPacket serverboundPlayerActionPacket = new ServerboundPlayerActionPacket(PlayerAction.START_DIGGING, position, Direction.VALUES[face], 0);
		this.sendJavaPacket(serverboundPlayerActionPacket);
	}

	public void playerItemPickup(long itemEntityId) {
		EntityManager.BedrockEntityInstance bedrockEntityInstance = this.entityManager.getBedrockEntity(itemEntityId);
		if (bedrockEntityInstance == null || !(bedrockEntityInstance instanceof ItemJavaEntityInstance.ItemBedrockEntityInstance)) {
			LogManager.getLogger().warn("Client sent item pickup with entity ID {} that does not exist or is not an item entity", itemEntityId);
			return;
		}
		ItemJavaEntityInstance javaEntityInstance = ((ItemJavaEntityInstance.ItemBedrockEntityInstance) bedrockEntityInstance).getJavaEntityInstance();
		javaEntityInstance.sendPickup();
	}

	public void updateSelectedHotbarItem(@NotNull MobEquipmentPacket mobEquipmentPacket) {
		if (mobEquipmentPacket.getRuntimeEntityId() != this.javaPlayerEntityInstance.bedrockEntityInstance.getInstanceId()) {
			LogManager.getLogger().warn("Unrecognised client MobEquipmentPacket (entity ID does not match player)");
			return;
		} else if (!(mobEquipmentPacket.getContainerId() == 0 || mobEquipmentPacket.getContainerId() == 125)) {
			LogManager.getLogger().warn("Unrecognised MobEquipmentPacket (unrecognised container ID {})", mobEquipmentPacket.getContainerId());
			return;
		}

		if (mobEquipmentPacket.getContainerId() == 0) {
			int hotbarSlot = mobEquipmentPacket.getHotbarSlot();
			if (hotbarSlot < 0 || hotbarSlot >= 7) {
				return;
			}
			this.bedrockSelectedHotbarSlot = hotbarSlot;

			ServerboundSetCarriedItemPacket serverboundSetCarriedItemPacket = new ServerboundSetCarriedItemPacket(this.bedrockSelectedHotbarSlot);
			this.sendJavaPacket(serverboundSetCarriedItemPacket);

			this.inventoryManager.sendClientHotbar(); // required because otherwise the client sometimes displays an old
														// item in the selected slot
		} else if (mobEquipmentPacket.getContainerId() == 125) {
			// switch between interact and break/pickup mode
			// we use the last two hotbar slots to represent these on the Java server, as
			// they should usually be empty

			int itemId = mobEquipmentPacket.getItem().getDefinition().getRuntimeId();
			if (itemId == 2258 || itemId == 2261) // pickup/punch
			{
				this.bedrockSelectedHotbarSlot = 7;
			} else if (itemId == 2259) // interact
			{
				this.bedrockSelectedHotbarSlot = 8;
			}

			ServerboundSetCarriedItemPacket serverboundSetCarriedItemPacket = new ServerboundSetCarriedItemPacket(this.bedrockSelectedHotbarSlot);
			this.sendJavaPacket(serverboundSetCarriedItemPacket);
		}
	}

	public void onGenoaInventoryOpen() {
		this.inventoryManager.sendClientGenoaInventory();
	}

	public void onGenoaInventoryChange(@NotNull GenoaInventoryDataPacket genoaInventoryDataPacket) {
		this.inventoryManager.onGenoaHotbarChange(genoaInventoryDataPacket.json);
	}

	public void onJavaItemPickupParticle(byte[] data) {
		try {
			ByteBuf buf = Unpooled.wrappedBuffer(data);
			MinecraftCodecHelper minecraftCodecHelper = (MinecraftCodecHelper) this.java.getCodecHelper();
			ItemStack itemStack = minecraftCodecHelper.readItemStack(buf);
			Vector3d pos = Vector3d.from(buf.readDouble(), buf.readDouble(), buf.readDouble());

			int javaId = itemStack.getId();
			JavaItems.BedrockMapping bedrockMapping = JavaItems.getBedrockMapping(javaId, this.fabricRegistryManager);
			if (bedrockMapping == null) {
				LogManager.getLogger().warn("Item pickup particle for item with no mapping {}", JavaItems.getName(javaId, this.fabricRegistryManager));
				return;
			}

			this.sendItemParticle(bedrockMapping.id, bedrockMapping.aux, pos.toFloat(), this.javaPlayerEntityInstance.bedrockEntityInstance.getInstanceId());
		} catch (NullPointerException exception) {
			LogManager.getLogger().warn("Server sent bad item pickup particle data", exception);
		}
	}

	public void onJavaSetCarriedItem(int slot) {
		if (slot != this.bedrockSelectedHotbarSlot) {
			LogManager.getLogger().warn("Server set selected hotbar slot to {}, client has requested {}", slot, this.bedrockSelectedHotbarSlot);

			ServerboundSetCarriedItemPacket serverboundSetCarriedItemPacket = new ServerboundSetCarriedItemPacket(this.bedrockSelectedHotbarSlot);
			this.sendJavaPacket(serverboundSetCarriedItemPacket);
		}
	}

	public void onJavaContainerSetContent(@NotNull ClientboundContainerSetContentPacket clientboundContainerSetContentPacket) {
		if (clientboundContainerSetContentPacket.getContainerId() == 0) {
			this.inventoryManager.syncInventoryFromServer();
		}
	}

	public void onJavaContainerSetSlot(@NotNull ClientboundContainerSetSlotPacket clientboundContainerSetSlotPacket) {
		if (clientboundContainerSetSlotPacket.getContainerId() == 0) {
			this.inventoryManager.syncInventoryFromServer();
		}
	}

	public void onJavaInventorySyncResponse(byte[] data) {
		try {
			ByteBuf buf = Unpooled.wrappedBuffer(data);
			MinecraftCodecHelper minecraftCodecHelper = (MinecraftCodecHelper) this.java.getCodecHelper();

			int count = minecraftCodecHelper.readVarInt(buf);
			ItemStack[] itemStacks = new ItemStack[count];
			for (int index = 0; index < count; index++) {
				ItemStack itemStack = minecraftCodecHelper.readItemStack(buf);
				if (itemStack == null) {
					LogManager.getLogger().warn("Server sent bad inventory sync response data (null item stack)");
					return;
				}
				itemStacks[index] = itemStack;
			}

			int hotbarCount = minecraftCodecHelper.readVarInt(buf);
			ItemStack[] hotbar = new ItemStack[hotbarCount];
			for (int index = 0; index < hotbarCount; index++) {
				ItemStack itemStack = minecraftCodecHelper.readItemStack(buf);
				hotbar[index] = itemStack;
			}

			this.inventoryManager.onInventorySyncResponse(itemStacks, hotbar);
		} catch (Exception exception) {
			LogManager.getLogger().warn("Server sent bad inventory sync response data", exception);
		}
	}

	public void onJavaSetHotbarResponse(byte[] data) {
		ByteBuf buf = Unpooled.wrappedBuffer(data);
		MinecraftCodecHelper minecraftCodecHelper = (MinecraftCodecHelper) this.java.getCodecHelper();
		boolean success = buf.readBoolean();
		this.inventoryManager.onSetHotbarResponse(success);
	}

	public void onGenoaPersonaMobRequest(@NotNull GenoaPersonaMobRequestPacket packet) {
		EntityManager.BedrockEntityInstance entity = this.entityManager.getBedrockEntity(packet.getUniqueEntityId());
		if (!(entity instanceof PersonaMobBedrockEntityInstance personaMob)) {
			LogManager.getLogger().warn("GenoaPersonaMobRequestPacket for unknown or non-persona entity {}", packet.getUniqueEntityId());
			return;
		}

		String skinId = packet.getSkinId() != null ? packet.getSkinId() : "";
		String skinData = packet.getSkinData() != null ? packet.getSkinData() : "";

		// Always clear selecting_skin animation state when client submits or cancels
		personaMob.sendMolangVariables(List.of(new GenoaMolangVariable("variable.selecting_skin", 0.0f)));

		if (skinId.isEmpty() && skinData.isEmpty()) {
			return;
		}

		if (personaMob.javaEntityId < 0) {
			return;
		}

		String ownerPlayfabId = this.playerConnectorPluginWrapper.getPlayerId();
		ByteBuf byteBuf = ByteBufAllocator.DEFAULT.buffer();
		try {
			MinecraftCodecHelper minecraftCodecHelper = (MinecraftCodecHelper) this.java.getCodecHelper();
			minecraftCodecHelper.writeVarInt(byteBuf, personaMob.javaEntityId);
			minecraftCodecHelper.writeString(byteBuf, skinId);
			minecraftCodecHelper.writeString(byteBuf, skinData);
			minecraftCodecHelper.writeString(byteBuf, ownerPlayfabId);
			byte[] data = new byte[byteBuf.readableBytes()];
			byteBuf.readBytes(data);
			this.sendJavaPacket(new ServerboundCustomPayloadPacket(Key.key("fountain", "persona_mob_skin"), data));
		} finally {
			byteBuf.release();
		}
	}

	public void sendItemParticle(int bedrockItemId, int bedrockItemDataValue, @NotNull Vector3f fromPosition, long pickedUpByRuntimeEntityId) {
		GenoaItemParticlePacket genoaItemParticlePacket = new GenoaItemParticlePacket();
		genoaItemParticlePacket.setRuntimeEntityId(pickedUpByRuntimeEntityId);
		genoaItemParticlePacket.setItemId(bedrockItemId);
		genoaItemParticlePacket.setItemDataValue(bedrockItemDataValue);
		genoaItemParticlePacket.setPosition(fromPosition);
		this.sendBedrockPacket(genoaItemParticlePacket);
	}

	public void sendBedrockPacket(@NotNull BedrockPacket packet) {
		if (this.disconnecting || this.disconnected) {
			return;
		}
		LogManager.getLogger().debug("[Bridge -> Bedrock] {}", packet.getClass().getSimpleName());
		this.bedrock.sendPacket(packet);
	}

	public void sendBedrockPacketImmediately(@NotNull BedrockPacket packet) {
		LogManager.getLogger().debug("[Bridge -> Bedrock] {} (immediately)", packet.getClass().getSimpleName());
		this.bedrock.sendPacketImmediately(packet);
	}

	public void sendJavaPacket(@NotNull MinecraftPacket packet) {
		LogManager.getLogger().debug("[Bridge -> Java] {}", packet.getClass().getSimpleName());
		this.java.send(packet);
	}
}
