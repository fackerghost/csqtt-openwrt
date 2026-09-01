include $(TOPDIR)/rules.mk
PKG_NAME:=wdtt-client
PKG_VERSION:=0.3.251
PKG_RELEASE:=26
PKG_LICENSE:=GPL-3.0-only
PKG_BUILD_DIR:=$(BUILD_DIR)/$(PKG_NAME)-$(PKG_VERSION)
include $(INCLUDE_DIR)/package.mk

define Package/wdtt-client
  SECTION:=net
  CATEGORY:=Network
  TITLE:=Headless WDTT TURN/WireGuard client
  URL:=https://github.com/ildarmaga/pwdtt-client
  DEPENDS:=+wireguard-tools +kmod-wireguard +ca-bundle +jsonfilter +curl +luci-base +rpcd
  PKGARCH:=aarch64_cortex-a53
  USERID:=wdtt=454:wdtt=454
endef

define Build/Prepare
	rm -rf $(PKG_BUILD_DIR); mkdir -p $(PKG_BUILD_DIR)
	$(CP) ./files/wdtt-client $(PKG_BUILD_DIR)/
endef
define Build/Compile
endef
define Package/wdtt-client/conffiles
/etc/config/wdtt-client
/etc/config/wdtt-updater
endef
define Package/wdtt-client/install
	$(INSTALL_DIR) $(1)/usr/sbin $(1)/etc/init.d $(1)/etc/config $(1)/etc/uci-defaults $(1)/var/run/wdtt-client
	$(INSTALL_DIR) $(1)/www/luci-static/resources/view/wdtt $(1)/usr/share/luci/menu.d $(1)/usr/share/rpcd/acl.d
	$(INSTALL_BIN) $(PKG_BUILD_DIR)/wdtt-client $(1)/usr/sbin/wdtt-client
	$(INSTALL_BIN) ./files/wdttctl $(1)/usr/sbin/wdttctl
	$(INSTALL_BIN) ./files/wdtt-watch $(1)/usr/sbin/wdtt-watch
	$(INSTALL_BIN) ./files/wdtt-led $(1)/usr/sbin/wdtt-led
	$(INSTALL_BIN) ./files/wdtt-button-toggle $(1)/usr/sbin/wdtt-button-toggle
	$(INSTALL_BIN) ./files/wdtt-button-setup $(1)/usr/sbin/wdtt-button-setup
	$(INSTALL_BIN) ./files/wdtt-package-updater $(1)/usr/sbin/wdtt-package-updater
	$(INSTALL_BIN) ./files/wdtt-client.init $(1)/etc/init.d/wdtt-client
	$(INSTALL_BIN) ./files/wdtt-led.init $(1)/etc/init.d/wdtt-led
	$(INSTALL_BIN) ./files/99-wdtt-button $(1)/etc/uci-defaults/99-wdtt-button
	$(INSTALL_BIN) ./files/98-wdtt-podkop-template $(1)/etc/uci-defaults/98-wdtt-podkop-template
	$(INSTALL_CONF) ./files/wdtt-client.config $(1)/etc/config/wdtt-client
	$(INSTALL_CONF) ./files/wdtt-updater.config $(1)/etc/config/wdtt-updater
	$(INSTALL_DATA) ./files/package-updates.js $(1)/www/luci-static/resources/view/wdtt/package-updates26.js
	$(INSTALL_DATA) ./files/wdtt-package-updater.menu.json $(1)/usr/share/luci/menu.d/wdtt-package-updater.json
	$(INSTALL_DATA) ./files/wdtt-package-updater.acl.json $(1)/usr/share/rpcd/acl.d/wdtt-package-updater.json
endef

define Package/wdtt-client/postinst
#!/bin/sh
[ -n "$${IPKG_INSTROOT}" ] && exit 0
/usr/sbin/wdtt-button-setup install >/dev/null 2>&1 || true
/etc/init.d/wdtt-led enable >/dev/null 2>&1 || true
/etc/init.d/wdtt-led restart >/dev/null 2>&1 || true
[ "$$(uci -q get wdtt-client.main.enabled 2>/dev/null)" = 1 ] && pidof wdtt-client >/dev/null 2>&1 && \
	ubus call service signal '{"name":"wdtt-client","instance":"core","signal":15}' >/dev/null 2>&1 || true
exit 0
endef
$(eval $(call BuildPackage,wdtt-client))
