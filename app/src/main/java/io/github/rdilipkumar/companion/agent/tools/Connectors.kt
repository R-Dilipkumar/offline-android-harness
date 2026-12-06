package io.github.rdilipkumar.companion.agent.tools

import io.github.rdilipkumar.companion.settings.AppSettings

class Connectors(val all: List<Connector>, private val settings: AppSettings) {
  init {
    val names = all.flatMap { connector -> connector.tools.map { it.spec.name } }
    val repeated = names.groupBy { it }.filterValues { it.size > 1 }.keys
    require(repeated.isEmpty()) { "Two connectors offer tools with the same name: $repeated" }
    require(all.map { it.id }.toSet().size == all.size) { "Two connectors share an id" }
  }

  fun isOn(connector: Connector): Boolean = settings.isConnectorOn(connector.id, connector.onByDefault)

  fun enabledTools(): List<Tool> = all.filter(::isOn).flatMap { it.tools }
}
