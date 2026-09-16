include $(TOPDIR)/rules.mk

PKG_NAME:=luci-app-modem-recovery
PKG_VERSION:=1.0
PKG_RELEASE:=16
PKGARCH:=all

include $(INCLUDE_DIR)/package.mk

define Package/luci-app-modem-recovery
  SECTION:=luci
  CATEGORY:=LuCI
  SUBMENU:=3. Applications
  TITLE:=LuCI modem hardware recovery
  DEPENDS:=+luci-base +rpcd +jsonfilter
endef

define Package/luci-app-modem-recovery/description
  Hardware reset and recovery button for ModemManager and luci-app-5gmodem interfaces.
endef

define Build/Compile
endef

define Package/luci-app-modem-recovery/conffiles
/etc/config/modem-recovery
endef

define Package/luci-app-modem-recovery/install
	$(INSTALL_DIR) $(1)/www/luci-static/resources/view/modem-recovery
	$(INSTALL_DIR) $(1)/usr/share/luci/menu.d $(1)/usr/share/rpcd/acl.d
	$(INSTALL_DIR) $(1)/usr/sbin $(1)/etc/init.d $(1)/etc/config
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/modem-recovery/main.js $(1)/www/luci-static/resources/view/modem-recovery/
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/modem-recovery/main.js $(1)/www/luci-static/resources/view/modem-recovery/main16.js
	$(INSTALL_DATA) ./root/usr/share/luci/menu.d/luci-app-modem-recovery.json $(1)/usr/share/luci/menu.d/
	$(INSTALL_DATA) ./root/usr/share/rpcd/acl.d/luci-app-modem-recovery.json $(1)/usr/share/rpcd/acl.d/
	$(INSTALL_BIN) ./root/usr/sbin/modem-recovery-worker $(1)/usr/sbin/
	$(INSTALL_BIN) ./root/usr/sbin/modem-recovery-trigger $(1)/usr/sbin/
	$(INSTALL_BIN) ./root/usr/sbin/modem-recovery-boot-check $(1)/usr/sbin/
	$(INSTALL_BIN) ./root/usr/sbin/modem-power-control $(1)/usr/sbin/
	$(INSTALL_BIN) ./root/etc/init.d/modem-recovery $(1)/etc/init.d/
	$(INSTALL_CONF) ./root/etc/config/modem-recovery $(1)/etc/config/
endef

$(eval $(call BuildPackage,luci-app-modem-recovery))
