include $(TOPDIR)/rules.mk
PKG_NAME:=csqtt-client
PKG_VERSION:=2.5.3
PKG_RELEASE:=5
PKG_LICENSE:=PolyForm-Noncommercial-1.0.0
PKG_BUILD_DIR:=$(BUILD_DIR)/$(PKG_NAME)-$(PKG_VERSION)
include $(INCLUDE_DIR)/package.mk

define Package/csqtt-client
  SECTION:=net
  CATEGORY:=Network
  TITLE:=CSQTT 2.5.3 TURN/TUN client for OpenWrt with VK Workspace
  URL:=https://github.com/fackerghost/csqtt-openwrt
  DEPENDS:=+libc +libgcc1 +kmod-tun +ca-bundle +curl +ip-tiny +jsonfilter +libubox
  PKGARCH:=aarch64_cortex-a53
  USERID:=csqtt=455:csqtt=455
endef

define Build/Prepare
	rm -rf $(PKG_BUILD_DIR); mkdir -p $(PKG_BUILD_DIR)
	$(CP) ./files/csqtt-client $(PKG_BUILD_DIR)/
	$(CP) ./src/csqtt-tunfd.c $(PKG_BUILD_DIR)/
endef
define Build/Compile
	$(TARGET_CC) $(TARGET_CFLAGS) $(TARGET_CPPFLAGS) $(TARGET_LDFLAGS) \
		-static -o $(PKG_BUILD_DIR)/csqtt-tunfd $(PKG_BUILD_DIR)/csqtt-tunfd.c
endef
define Package/csqtt-client/conffiles
/etc/config/csqtt-client
endef
define Package/csqtt-client/install
	$(INSTALL_DIR) $(1)/usr/sbin $(1)/etc/init.d $(1)/etc/config $(1)/etc/uci-defaults $(1)/var/run/csqtt-client
	$(INSTALL_DIR) $(1)/etc/hotplug.d/iface
	$(INSTALL_DIR) $(1)/usr/share/licenses/csqtt-client/gooby
	$(INSTALL_BIN) $(PKG_BUILD_DIR)/csqtt-client $(1)/usr/sbin/csqtt-client
	$(INSTALL_BIN) $(PKG_BUILD_DIR)/csqtt-tunfd $(1)/usr/sbin/csqtt-tunfd
	$(INSTALL_BIN) ./files/csqtt-run $(1)/usr/sbin/csqtt-run
	$(INSTALL_BIN) ./files/csqttctl $(1)/usr/sbin/csqttctl
	$(INSTALL_BIN) ./files/csqtt-watch $(1)/usr/sbin/csqtt-watch
	$(INSTALL_BIN) ./files/csqtt-led $(1)/usr/sbin/csqtt-led
	$(INSTALL_BIN) ./files/csqtt-button-toggle $(1)/usr/sbin/csqtt-button-toggle
	$(INSTALL_BIN) ./files/csqtt-button-setup $(1)/usr/sbin/csqtt-button-setup
	$(INSTALL_BIN) ./files/csqtt-client.init $(1)/etc/init.d/csqtt-client
	$(INSTALL_BIN) ./files/csqtt-led.init $(1)/etc/init.d/csqtt-led
	$(INSTALL_BIN) ./files/99-csqtt-button $(1)/etc/uci-defaults/99-csqtt-button
	$(INSTALL_BIN) ./files/99-csqtt-client $(1)/etc/hotplug.d/iface/99-csqtt-client
	$(INSTALL_CONF) ./files/csqtt-client.config $(1)/etc/config/csqtt-client
	$(INSTALL_DATA) ./files/licenses/LICENSE $(1)/usr/share/licenses/csqtt-client/LICENSE
	$(INSTALL_DATA) ./files/licenses/NOTICE.md $(1)/usr/share/licenses/csqtt-client/NOTICE.md
	$(INSTALL_DATA) ./files/licenses/gooby/LICENSE $(1)/usr/share/licenses/csqtt-client/gooby/LICENSE
	$(INSTALL_DATA) ./files/licenses/gooby/NOTICE $(1)/usr/share/licenses/csqtt-client/gooby/NOTICE
endef

define Package/csqtt-client/postinst
#!/bin/sh
[ -n "$${IPKG_INSTROOT}" ] && exit 0
[ "$$(uci -q get csqtt-client.main.button_toggle 2>/dev/null)" = 1 ] && /usr/sbin/csqtt-button-setup install >/dev/null 2>&1 || true
[ "$$(uci -q get csqtt-client.main.autostart 2>/dev/null)" = 1 ] && \
	/etc/init.d/csqtt-client enable >/dev/null 2>&1 || /etc/init.d/csqtt-client disable >/dev/null 2>&1 || true
/etc/init.d/csqtt-led enable >/dev/null 2>&1 || true
/etc/init.d/csqtt-led restart >/dev/null 2>&1 || true
[ "$$(uci -q get csqtt-client.main.enabled 2>/dev/null)" = 1 ] && pidof csqtt-client >/dev/null 2>&1 && \
	ubus call service signal '{"name":"csqtt-client","instance":"core","signal":15}' >/dev/null 2>&1 || true
exit 0
endef
$(eval $(call BuildPackage,csqtt-client))
