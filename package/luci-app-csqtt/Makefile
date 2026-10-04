include $(TOPDIR)/rules.mk

PKG_NAME:=luci-app-csqtt
PKG_VERSION:=1.0
PKG_RELEASE:=22
PKGARCH:=all

include $(INCLUDE_DIR)/package.mk

define Package/luci-app-csqtt
  SECTION:=luci
  CATEGORY:=LuCI
  SUBMENU:=3. Applications
  TITLE:=LuCI for CSQTT / CSQTT client
  DEPENDS:=+csqtt-client +luci-base +rpcd
endef

define Package/luci-app-csqtt/description
  Browser interface for the CSQTT / CSQTT TURN and TUN client.
endef

define Build/Compile
endef

define Package/luci-app-csqtt/install
	$(INSTALL_DIR) $(1)/www $(1)/usr/share/luci/menu.d $(1)/usr/share/rpcd/acl.d
	$(CP) ./htdocs/* $(1)/www/
	find $(1)/www -type d -exec chmod 0755 {} \;
	find $(1)/www -type f -exec chmod 0644 {} \;
	$(INSTALL_DATA) ./htdocs/luci-static/resources/csqtt/theme.js $(1)/www/luci-static/resources/csqtt/theme21.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/csqtt/home.js $(1)/www/luci-static/resources/view/csqtt/home21.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/csqtt/podkop.js $(1)/www/luci-static/resources/view/csqtt/podkop21.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/csqtt/import.js $(1)/www/luci-static/resources/view/csqtt/import21.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/csqtt/settings.js $(1)/www/luci-static/resources/view/csqtt/settings21.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/csqtt/captcha.js $(1)/www/luci-static/resources/view/csqtt/captcha21.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/csqtt/logs.js $(1)/www/luci-static/resources/view/csqtt/logs21.js
	$(INSTALL_DATA) ./htdocs/luci-static/resources/view/csqtt/router-led.js $(1)/www/luci-static/resources/view/csqtt/router-led21.js
	$(INSTALL_DATA) ./root/usr/share/luci/menu.d/luci-app-csqtt.json $(1)/usr/share/luci/menu.d/
	$(INSTALL_DATA) ./root/usr/share/rpcd/acl.d/luci-app-csqtt.json $(1)/usr/share/rpcd/acl.d/
endef

$(eval $(call BuildPackage,luci-app-csqtt))
