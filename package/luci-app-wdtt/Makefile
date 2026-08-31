include $(TOPDIR)/rules.mk

PKG_NAME:=luci-app-wdtt
PKG_VERSION:=1.0
PKG_RELEASE:=23
PKGARCH:=all

include $(INCLUDE_DIR)/package.mk

define Package/luci-app-wdtt
  SECTION:=luci
  CATEGORY:=LuCI
  SUBMENU:=3. Applications
  TITLE:=LuCI for WDTT client
  DEPENDS:=+wdtt-client +luci-base +luci-proto-wireguard +rpcd
endef

define Package/luci-app-wdtt/description
  Browser interface for the WDTT TURN and WireGuard client.
endef

define Build/Compile
endef

define Package/luci-app-wdtt/install
	$(INSTALL_DIR) $(1)/www $(1)/usr/share/luci/menu.d $(1)/usr/share/rpcd/acl.d
	$(CP) ./htdocs/* $(1)/www/
	find $(1)/www -type d -exec chmod 0755 {} \;
	find $(1)/www -type f -exec chmod 0644 {} \;
	$(INSTALL_DATA) ./htdocs/luci-static/resources/wdtt/theme.js $(1)/www/luci-static/resources/wdtt/theme18.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/wdtt/home.js $(1)/www/luci-static/resources/view/wdtt/home21.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/wdtt/podkop.js $(1)/www/luci-static/resources/view/wdtt/podkop22.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/wdtt/podkop-vpn.js $(1)/www/luci-static/resources/view/wdtt/podkop-vpn23.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/wdtt/import.js $(1)/www/luci-static/resources/view/wdtt/import16.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/wdtt/settings.js $(1)/www/luci-static/resources/view/wdtt/settings21.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/wdtt/captcha.js $(1)/www/luci-static/resources/view/wdtt/captcha16.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/wdtt/logs.js $(1)/www/luci-static/resources/view/wdtt/logs16.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/wdtt/router-led.js $(1)/www/luci-static/resources/view/wdtt/router-led24.js
	$(INSTALL_DATA) ./root/usr/share/luci/menu.d/luci-app-wdtt.json $(1)/usr/share/luci/menu.d/
	$(INSTALL_DATA) ./root/usr/share/rpcd/acl.d/luci-app-wdtt.json $(1)/usr/share/rpcd/acl.d/
endef

$(eval $(call BuildPackage,luci-app-wdtt))
