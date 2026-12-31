package com.toolbox.allinone.network

import org.xbill.DNS.Lookup
import org.xbill.DNS.Name
import org.xbill.DNS.ReverseMap
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type
import java.time.Duration

enum class DnsRecordType(val label: String) {
    A("A"),
    AAAA("AAAA"),
    MX("MX"),
    TXT("TXT"),
    NS("NS"),
    CNAME("CNAME"),
    SOA("SOA"),
    SRV("SRV"),
    CAA("CAA"),
    PTR("PTR"),
}

enum class DnsResolverChoice(val label: String, val server: String?) {
    SYSTEM("系统 DNS", null),
    CLOUDFLARE("Cloudflare 1.1.1.1", "1.1.1.1"),
    GOOGLE("Google 8.8.8.8", "8.8.8.8"),
}

data class DnsRecordAnswer(
    val name: String,
    val type: String,
    val ttl: Long,
    val data: String,
)

data class DnsQueryResult(
    val host: String,
    val type: DnsRecordType,
    val resolver: DnsResolverChoice,
    val latencyMs: Long,
    val success: Boolean,
    val answers: List<DnsRecordAnswer>,
    val message: String,
)

/**
 * R76 / 开源清单 #38：完整 DNS 记录查询。
 * 直接依赖 dnsjava 3.6.5（BSD-3-Clause），支持 A/AAAA/MX/TXT/NS/CNAME/SOA/SRV/CAA/PTR，
 * 可选系统解析器或 Cloudflare / Google 公共 DNS，并输出 TTL 与原始 RDATA。
 */
object DnsLookup {
    private val IPV4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
    private val IPV6 = Regex("^[0-9a-fA-F:]+$")

    fun query(host: String, recordType: DnsRecordType, resolverChoice: DnsResolverChoice): DnsQueryResult {
        val target = host.trim().removePrefix("http://").removePrefix("https://").substringBefore('/')
        if (target.isBlank()) {
            return DnsQueryResult(target, recordType, resolverChoice, 0, false, emptyList(), "请输入域名或 IP")
        }
        val started = System.nanoTime()
        return runCatching {
            val name = if (recordType == DnsRecordType.PTR && (IPV4.matches(target) || (target.contains(':') && IPV6.matches(target)))) {
                ReverseMap.fromAddress(target)
            } else {
                Name.fromString(if (target.endsWith(".")) target else "$target.")
            }
            val lookup = Lookup(name, dnsType(recordType))
            resolverChoice.server?.let { server ->
                val resolver = SimpleResolver(server).apply {
                    setTimeout(Duration.ofSeconds(5))
                }
                lookup.setResolver(resolver)
            }
            lookup.setCache(null)
            val records = lookup.run()
            val latency = (System.nanoTime() - started) / 1_000_000
            if (records != null && records.isNotEmpty()) {
                val answers = records.map { record ->
                    DnsRecordAnswer(
                        name = record.name.toString(),
                        type = Type.string(record.type),
                        ttl = record.ttl,
                        data = record.rdataToString(),
                    )
                }
                DnsQueryResult(
                    host = target,
                    type = recordType,
                    resolver = resolverChoice,
                    latencyMs = latency,
                    success = true,
                    answers = answers,
                    message = "查询成功 · ${answers.size} 条记录 · ${latency} ms",
                )
            } else {
                DnsQueryResult(
                    host = target,
                    type = recordType,
                    resolver = resolverChoice,
                    latencyMs = latency,
                    success = false,
                    answers = emptyList(),
                    message = describeFailure(lookup.result, recordType),
                )
            }
        }.getOrElse { throwable ->
            val latency = (System.nanoTime() - started) / 1_000_000
            DnsQueryResult(
                host = target,
                type = recordType,
                resolver = resolverChoice,
                latencyMs = latency,
                success = false,
                answers = emptyList(),
                message = "查询失败：${throwable.message ?: throwable.javaClass.simpleName}",
            )
        }
    }

    private fun dnsType(type: DnsRecordType): Int = when (type) {
        DnsRecordType.A -> Type.A
        DnsRecordType.AAAA -> Type.AAAA
        DnsRecordType.MX -> Type.MX
        DnsRecordType.TXT -> Type.TXT
        DnsRecordType.NS -> Type.NS
        DnsRecordType.CNAME -> Type.CNAME
        DnsRecordType.SOA -> Type.SOA
        DnsRecordType.SRV -> Type.SRV
        DnsRecordType.CAA -> Type.CAA
        DnsRecordType.PTR -> Type.PTR
    }

    private fun describeFailure(code: Int, type: DnsRecordType): String = when (code) {
        Lookup.HOST_NOT_FOUND -> "域名不存在（NXDOMAIN）"
        Lookup.TYPE_NOT_FOUND -> "域名存在，但没有 ${type.label} 记录（NODATA）"
        Lookup.TRY_AGAIN -> "解析超时或 DNS 服务器暂时不可用，请切换解析器重试"
        Lookup.UNRECOVERABLE -> "域名格式无效或解析器返回不可恢复错误"
        else -> "未找到 ${type.label} 记录（结果码 $code）"
    }
}