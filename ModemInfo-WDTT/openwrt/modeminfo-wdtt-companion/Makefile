include $(TOPDIR)/rules.mk

PKG_NAME:=modeminfo-wdtt-companion
PKG_VERSION:=1.0
PKG_RELEASE:=3
PKG_LICENSE:=GPL-3.0-only
PKGARCH:=all

include $(INCLUDE_DIR)/package.mk

define Package/modeminfo-wdtt-companion
  SECTION:=net
  CATEGORY:=Network
  TITLE:=ModemInfo companion for WDTT
  DEPENDS:=+wdtt-client +jsonfilter +wireguard-tools
endef

define Package/modeminfo-wdtt-companion/description
  Restricted command interface used by the ModemInfo Android application to manage WDTT.
endef

define Build/Compile
endef

define Package/modeminfo-wdtt-companion/install
	$(INSTALL_DIR) $(1)/usr/sbin
	$(INSTALL_BIN) ./files/modeminfo-wdtt $(1)/usr/sbin/modeminfo-wdtt
endef

$(eval $(call BuildPackage,modeminfo-wdtt-companion))
