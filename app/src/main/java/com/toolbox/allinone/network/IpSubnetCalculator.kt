package com.toolbox.allinone.network

import inet.ipaddr.IPAddress
import inet.ipaddr.IPAddressString
import java.math.BigInteger

/**
 * 子网计算所需的地址信息。
 * 所有地址均为不带前缀长度的规范文本；前缀长度单独保存在 [prefixLength]。
 */
data class IpSubnetInfo(
    val family: String,
    val prefixLength: Int,
    val networkCidr: String,
    val networkAddress: String,
    val broadcastAddress: String?,
    val firstUsable: String,
    val lastUsable: String,
    val netmask: String,
    val hostMask: String,
    val totalAddresses: String,
    val usableAddresses: String,
    val category: String,
)

/**
 * 基于 IPAddress 库的 IPv4 / IPv6 子网计算器。
 * 支持带 CIDR 前缀的地址、带点分十进制掩码的地址，以及不带前缀的单个地址（按 /32 或 /128 处理）。
 */
object IpSubnetCalculator {
    private const val ALLOWED_CHARS = "0123456789abcdefABCDEF.:/"

    fun calculate(input: String): IpSubnetInfo {
        val raw = input.trim()
        if (raw.isEmpty()) {
            throw IllegalArgumentException("请输入 IP 或 CIDR，例如 192.168.1.10/24")
        }
        if (raw.any { it.isWhitespace() } || raw.any { it !in ALLOWED_CHARS }) {
            throw IllegalArgumentException("仅支持 IPv4 / IPv6 地址或 CIDR，例如 192.168.1.10/24")
        }
        val parsed = IPAddressString(raw)
        if (!parsed.isValid) {
            throw IllegalArgumentException("IP 地址或前缀格式不正确（IPv4 前缀 0–32，IPv6 前缀 0–128）")
        }
        val address = try {
            parsed.toAddress()
        } catch (e: Exception) {
            throw IllegalArgumentException("IP 地址或前缀格式不正确（IPv4 前缀 0–32，IPv6 前缀 0–128）")
        }
        val bits = address.bitCount
        val explicitPrefix = address.networkPrefixLength
        val prefix = explicitPrefix ?: bits
        if (prefix !in 0..bits) {
            throw IllegalArgumentException("前缀长度超出范围")
        }
        val block = if (explicitPrefix == null) address.toPrefixBlock(bits) else address.toPrefixBlock()
        val zeroHost = block.toZeroHost()
        val maxHost = block.toMaxHost()
        val network = zeroHost.canonicalAddress()
        val last = maxHost.canonicalAddress()
        val isIpv4 = address.isIPv4
        val isHostRoute = prefix == bits
        val isPointToPointV4 = isIpv4 && prefix == bits - 1

        val firstUsable: String
        val lastUsable: String
        if (isHostRoute) {
            firstUsable = network
            lastUsable = network
        } else if (isPointToPointV4) {
            // RFC 3021：/31 点对点链路两个地址都可用，不再保留网络地址和广播地址。
            firstUsable = network
            lastUsable = last
        } else if (isIpv4) {
            firstUsable = zeroHost.increment().canonicalAddress()
            lastUsable = maxHost.decrement().canonicalAddress()
        } else {
            // IPv6 无广播地址；前缀的全零地址作为子网路由器任播，其余地址可用。
            firstUsable = zeroHost.increment().canonicalAddress()
            lastUsable = last
        }

        val total = BigInteger.ONE.shiftLeft(bits - prefix)
        val usable = when {
            isHostRoute -> BigInteger.ONE
            isIpv4 && prefix == bits - 1 -> total
            isIpv4 -> total.subtract(BigInteger.valueOf(2))
            else -> total.subtract(BigInteger.ONE)
        }
        val broadcast = if (isIpv4 && prefix <= bits - 2) last else null

        return IpSubnetInfo(
            family = if (isIpv4) "IPv4" else "IPv6",
            prefixLength = prefix,
            networkCidr = "$network/$prefix",
            networkAddress = network,
            broadcastAddress = broadcast,
            firstUsable = firstUsable,
            lastUsable = lastUsable,
            netmask = block.networkMask.canonicalAddress(),
            hostMask = block.hostMask.canonicalAddress(),
            totalAddresses = total.toString(),
            usableAddresses = usable.toString(),
            category = classify(zeroHostBytes = zeroHost.bytes, isIpv4 = isIpv4),
        )
    }

    private fun IPAddress.canonicalAddress(): String = toCanonicalString().substringBefore('/')

    private fun classify(zeroHostBytes: ByteArray, isIpv4: Boolean): String {
        val b = zeroHostBytes.map { it.toInt() and 0xFF }
        if (isIpv4) {
            if (b.size < 4) return "IPv4 地址"
            val a = b[0]
            val x = b[1]
            return when {
                a == 0 -> "保留地址（本网络）"
                a == 10 -> "私有地址"
                a == 100 && x in 64..127 -> "运营商级 NAT 地址"
                a == 127 -> "环回地址"
                a == 169 && x == 254 -> "链路本地地址"
                a == 172 && x in 16..31 -> "私有地址"
                a == 192 && x == 168 -> "私有地址"
                a == 192 && x == 0 && b[2] == 2 -> "文档示例地址"
                a == 198 && x in 18..19 -> "基准测试地址"
                a == 198 && x == 51 && b[2] == 100 -> "文档示例地址"
                a == 203 && x == 0 && b[2] == 113 -> "文档示例地址"
                a in 224..239 -> "组播地址"
                a == 255 && x == 255 && b[2] == 255 && b[3] == 255 -> "受限广播地址"
                a >= 240 -> "保留地址"
                else -> "公网地址"
            }
        }
        if (b.size < 16) return "IPv6 地址"
        val first = b[0]
        val second = b[1]
        return when {
            b.all { it == 0 } -> "未指定地址"
            b.take(15).all { it == 0 } && b[15] == 1 -> "环回地址"
            first == 0xfe && (second and 0xc0) == 0x80 -> "链路本地地址"
            first == 0xfe && (second and 0xc0) == 0xc0 -> "站点本地地址（已弃用）"
            (first and 0xfe) == 0xfc -> "唯一本地地址（私有）"
            first == 0xff -> "组播地址"
            (first and 0xe0) == 0x20 -> "全球单播地址"
            else -> "其他地址"
        }
    }

    /** 给十进制计数字符串加千位分隔符，便于在界面阅读。 */
    fun formatCount(raw: String): String {
        if (raw.length <= 3) return raw
        val builder = StringBuilder()
        val firstGroup = raw.length % 3
        if (firstGroup > 0) {
            builder.append(raw, 0, firstGroup)
        }
        var index = firstGroup
        while (index < raw.length) {
            if (builder.isNotEmpty()) builder.append(',')
            builder.append(raw, index, index + 3)
            index += 3
        }
        return builder.toString()
    }
}