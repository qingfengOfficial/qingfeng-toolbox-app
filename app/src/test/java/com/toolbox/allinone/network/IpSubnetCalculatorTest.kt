package com.toolbox.allinone.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class IpSubnetCalculatorTest {

    @Test
    fun ipv4Slash24ComputesRangeAndCounts() {
        val info = IpSubnetCalculator.calculate("192.168.1.10/24")
        assertEquals("IPv4", info.family)
        assertEquals(24, info.prefixLength)
        assertEquals("192.168.1.0/24", info.networkCidr)
        assertEquals("192.168.1.0", info.networkAddress)
        assertEquals("192.168.1.255", info.broadcastAddress)
        assertEquals("192.168.1.1", info.firstUsable)
        assertEquals("192.168.1.254", info.lastUsable)
        assertEquals("255.255.255.0", info.netmask)
        assertEquals("0.0.0.255", info.hostMask)
        assertEquals("256", info.totalAddresses)
        assertEquals("254", info.usableAddresses)
        assertEquals("私有地址", info.category)
    }

    @Test
    fun bareIpv4DefaultsToHostPrefix() {
        val info = IpSubnetCalculator.calculate("10.1.2.3")
        assertEquals("IPv4", info.family)
        assertEquals(32, info.prefixLength)
        assertEquals("10.1.2.3/32", info.networkCidr)
        assertEquals("10.1.2.3", info.networkAddress)
        assertNull(info.broadcastAddress)
        assertEquals("10.1.2.3", info.firstUsable)
        assertEquals("10.1.2.3", info.lastUsable)
        assertEquals("255.255.255.255", info.netmask)
        assertEquals("0.0.0.0", info.hostMask)
        assertEquals("1", info.totalAddresses)
        assertEquals("1", info.usableAddresses)
        assertEquals("私有地址", info.category)
    }

    @Test
    fun ipv4Slash31UsesPointToPointRule() {
        val info = IpSubnetCalculator.calculate("1.2.3.4/31")
        assertEquals("1.2.3.4/31", info.networkCidr)
        assertNull(info.broadcastAddress)
        assertEquals("1.2.3.4", info.firstUsable)
        assertEquals("1.2.3.5", info.lastUsable)
        assertEquals("2", info.totalAddresses)
        assertEquals("2", info.usableAddresses)
        assertEquals("公网地址", info.category)
    }

    @Test
    fun ipv4Slash8ReservesNetworkAndBroadcast() {
        val info = IpSubnetCalculator.calculate("10.0.0.0/8")
        assertEquals("10.0.0.0/8", info.networkCidr)
        assertEquals("10.255.255.255", info.broadcastAddress)
        assertEquals("10.0.0.1", info.firstUsable)
        assertEquals("10.255.255.254", info.lastUsable)
        assertEquals("16777216", info.totalAddresses)
        assertEquals("16777214", info.usableAddresses)
        assertEquals("0.255.255.255", info.hostMask)
        assertEquals("私有地址", info.category)
        assertEquals("16,777,216", IpSubnetCalculator.formatCount(info.totalAddresses))
    }

    @Test
    fun ipv4SpecialCategoriesAreClassified() {
        assertEquals("环回地址", IpSubnetCalculator.calculate("127.0.0.1/32").category)
        assertEquals("链路本地地址", IpSubnetCalculator.calculate("169.254.10.2/16").category)
        assertEquals("组播地址", IpSubnetCalculator.calculate("224.0.0.1/4").category)
        assertEquals("运营商级 NAT 地址", IpSubnetCalculator.calculate("100.64.0.1/10").category)
        assertEquals("受限广播地址", IpSubnetCalculator.calculate("255.255.255.255/32").category)
    }

    @Test
    fun ipv6Slash64ComputesRangeAndCounts() {
        val info = IpSubnetCalculator.calculate("2001:db8::1/64")
        assertEquals("IPv6", info.family)
        assertEquals(64, info.prefixLength)
        assertEquals("2001:db8::/64", info.networkCidr)
        assertEquals("2001:db8::", info.networkAddress)
        assertNull(info.broadcastAddress)
        assertEquals("2001:db8::1", info.firstUsable)
        assertEquals("2001:db8::ffff:ffff:ffff:ffff", info.lastUsable)
        assertEquals("ffff:ffff:ffff:ffff::", info.netmask)
        assertEquals("::ffff:ffff:ffff:ffff", info.hostMask)
        assertEquals("18446744073709551616", info.totalAddresses)
        assertEquals("18446744073709551615", info.usableAddresses)
        assertEquals("全球单播地址", info.category)
        assertEquals("18,446,744,073,709,551,616", IpSubnetCalculator.formatCount(info.totalAddresses))
    }

    @Test
    fun ipv6CategoriesAndHostRoute() {
        assertEquals("环回地址", IpSubnetCalculator.calculate("::1/128").category)
        assertEquals("未指定地址", IpSubnetCalculator.calculate("::/128").category)
        assertEquals("链路本地地址", IpSubnetCalculator.calculate("fe80::1/64").category)
        assertEquals("唯一本地地址（私有）", IpSubnetCalculator.calculate("fd00::1/64").category)
        assertEquals("组播地址", IpSubnetCalculator.calculate("ff02::1/16").category)
        val host = IpSubnetCalculator.calculate("2001:db8::1/128")
        assertEquals("2001:db8::1/128", host.networkCidr)
        assertEquals("1", host.totalAddresses)
        assertEquals("1", host.usableAddresses)
    }

    @Test
    fun invalidInputsGiveReadableErrors() {
        val empty = assertThrows(IllegalArgumentException::class.java) { IpSubnetCalculator.calculate("  ") }
        assertEquals("请输入 IP 或 CIDR，例如 192.168.1.10/24", empty.message)
        val badPrefix = assertThrows(IllegalArgumentException::class.java) { IpSubnetCalculator.calculate("192.168.1.1/33") }
        assertEquals("IP 地址或前缀格式不正确（IPv4 前缀 0–32，IPv6 前缀 0–128）", badPrefix.message)
        assertThrows(IllegalArgumentException::class.java) { IpSubnetCalculator.calculate("192.168.1.*") }
        assertThrows(IllegalArgumentException::class.java) { IpSubnetCalculator.calculate("192.168.1.1-5") }
    }
}
