package io.github.rdilipkumar.companion.ui

import io.github.rdilipkumar.companion.connectors.custom.PackConnector
import io.github.rdilipkumar.companion.agent.tools.Need
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.agent.BrainState
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.connectors.custom.CustomAction
import io.github.rdilipkumar.companion.connectors.custom.CustomParam
import io.github.rdilipkumar.companion.connectors.custom.CustomTool
import io.github.rdilipkumar.companion.connectors.custom.CustomToolsConnector
import io.github.rdilipkumar.companion.connectors.custom.CustomTools
import io.github.rdilipkumar.companion.connectors.custom.WorkflowStep
import io.github.rdilipkumar.companion.connectors.custom.Workflows
import io.github.rdilipkumar.companion.settings.ToolConfig
import kotlinx.coroutines.launch

/** One app's actions and workflows: the user's own grouped by the app they're for, or one installed kit. */
private class AppGroup(val title: String, val tools: List<Tool>, val pack: PackConnector?)

/**
 * The sandbox: the user's apps, each with its actions and workflows (made by hand, by the model, or added from a
 * starter kit), then the built-in tools folded away below.
 */
@Composable
fun ToolsSection(viewModel: CompanionViewModel, isMet: (Need) -> Boolean, setUp: (Need) -> Unit) {
  val configs by viewModel.toolConfigs.collectAsStateWithLifecycle()
  val connectorChoices by viewModel.settings.connectorChoices.collectAsStateWithLifecycle()
  val developer by viewModel.settings.developerUnlocked.collectAsStateWithLifecycle()
  val customTools by viewModel.customTools.collectAsStateWithLifecycle()
  val installedPacks by viewModel.installedPacks.collectAsStateWithLifecycle()
  val customError by viewModel.customToolsError.collectAsStateWithLifecycle()
  var editing by remember { mutableStateOf<CustomTool?>(null) }
  var making by rememberSaveable { mutableStateOf<CustomAction?>(null) }
  var addingKit by rememberSaveable { mutableStateOf(false) }
  var showBuiltIn by rememberSaveable { mutableStateOf(false) }
  var packMessage by rememberSaveable { mutableStateOf<String?>(null) }
  val importFrom = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) packMessage = viewModel.importPackFrom(uri)
  }
  var exporting by rememberSaveable { mutableStateOf<String?>(null) }
  val exportTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    val slug = exporting
    if (uri != null) packMessage = if (slug == null) viewModel.exportActions(uri) else viewModel.exportPack(slug, uri)
    exporting = null
  }
  var query by rememberSaveable { mutableStateOf("") }
  val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
  fun matches(tool: Tool, group: String): Boolean {
    if (words.isEmpty()) return true
    val text = "${tool.spec.name.replace('_', ' ')} ${tool.spec.name} ${tool.spec.description} $group".lowercase()
    return words.all { it in text }
  }

  val customConnector = viewModel.connectors.all.filterIsInstance<CustomToolsConnector>().firstOrNull()
  val ownTools = customConnector?.tools.orEmpty().filter { tool -> customTools.any { it.name == tool.spec.name } }
  val groups = remember(customTools, installedPacks, ownTools) {
    ownTools.groupBy { tool -> viewModel.appLabel(CustomTools.appOf(customTools.first { it.name == tool.spec.name })) }
      .map { (app, tools) -> AppGroup(app, tools, null) }
      .sortedBy { it.title.lowercase() } +
      viewModel.connectors.all.filterIsInstance<PackConnector>().map { AppGroup(it.title, it.tools, it) }
  }

  SectionTitle(
    "Your apps",
    "What the assistant can do in your apps: actions (one step) and workflows (steps in order). It starts empty. Add a " +
      "starter kit, make your own, or just ask in the chat: when nothing fits, it explores the app, tries a way, and " +
      "offers to save what worked. Everything new starts switched off until you check it.",
  )
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(onClick = { making = CustomAction.INTENT }) { Text("Make an action") }
    OutlinedButton(onClick = { making = CustomAction.WORKFLOW }) { Text("Make a workflow") }
  }
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(onClick = { addingKit = true }) { Text("Starter kits") }
    OutlinedButton(onClick = { importFrom.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("From a file") }
  }
  packMessage?.let { Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = harness.ink2) }
  customError?.let { Text(it, color = harness.heavy, fontSize = 13.sp) }
  OutlinedTextField(
    value = query,
    onValueChange = { query = it },
    label = { Text("Search, like keep or wifi") },
    singleLine = true,
    modifier = Modifier.fillMaxWidth(),
  )
  if (groups.isEmpty()) {
    Text(
      "No apps yet. Try a starter kit, or ask in the chat, like \"add milk to my Keep list\".",
      fontSize = 13.sp,
      lineHeight = 18.sp,
      color = harness.ink2,
    )
  }
  groups.forEach { group ->
    val tools = group.tools.filter { matches(it, group.title) }
    if (words.isNotEmpty() && tools.isEmpty()) return@forEach
    val groupOn = group.pack?.let { connectorChoices[it.id] ?: it.onByDefault } ?: true
    SurfaceCard(padded = false) {
      Column(Modifier.padding(bottom = 6.dp)) {
        val onCount = group.tools.count { (configs[it.spec.name] ?: ToolConfig()).isOn(it.spec) }
        val workflows = customTools.count { custom -> custom.action == CustomAction.WORKFLOW && group.tools.any { it.spec.name == custom.name } } +
          (group.pack?.pack?.actions?.count { it.action == CustomAction.WORKFLOW } ?: 0)
        ConnectorHeader(
          title = group.title,
          description = group.pack?.description.orEmpty(),
          counts = "${group.tools.size - workflows} actions, $workflows workflows · $onCount on",
          on = groupOn,
          onSwitch = { on -> group.pack?.let { viewModel.setConnectorOn(it.id, on) } },
          unmet = group.tools.flatMap { it.spec.needs }.toSet().filterNot(isMet),
          setUp = setUp,
          switchable = group.pack != null,
        )
        group.pack?.let { pack ->
          Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = {
              exporting = pack.slug
              exportTo.launch("${pack.slug}.json")
            }) { Text("Export") }
            TextButton(onClick = { packMessage = viewModel.removePack(pack.slug) }) { Text("Remove") }
          }
        }
        tools.forEach { tool ->
          HorizontalDivider(color = harness.line)
          val custom = customTools.firstOrNull { it.name == tool.spec.name }.takeIf { group.pack == null }
          ToolRow(
            viewModel = viewModel,
            tool = tool,
            config = configs[tool.spec.name] ?: ToolConfig(),
            enabled = groupOn,
            developer = developer,
            onEdit = custom?.let { { editing = it } },
            steps = (custom ?: group.pack?.pack?.actions?.firstOrNull { it.name == tool.spec.name })?.steps.orEmpty(),
          )
        }
      }
    }
  }
  if (customTools.isNotEmpty()) {
    TextButton(onClick = {
      exporting = null
      exportTo.launch("rodeai-actions.json")
    }) { Text("Export your actions and workflows") }
  }

  SectionTitle(
    "Built-in tools",
    "The few tools that need code: the time and phone status, opening apps and links, screen control, files, the shell, " +
      "memory, and the tools the assistant uses to find, explore and make actions. Your actions and workflows are built from them.",
  )
  OutlinedButton(onClick = { showBuiltIn = !showBuiltIn }) { Text(if (showBuiltIn) "Hide built-in tools" else "Show built-in tools") }
  if (showBuiltIn) {
    viewModel.connectors.all.filter { it !is PackConnector }.forEach { connector ->
      val connectorOn = connectorChoices[connector.id] ?: connector.onByDefault
      val allTools = connector.tools.filter { tool -> customTools.none { it.name == tool.spec.name } }
      val tools = allTools.filter { matches(it, connector.title) }
      if (tools.isEmpty()) return@forEach
      SurfaceCard(padded = false) {
        Column(Modifier.padding(bottom = 6.dp)) {
          val onCount = allTools.count { (configs[it.spec.name] ?: ToolConfig()).isOn(it.spec) }
          ConnectorHeader(
            title = connector.title,
            description = connector.description,
            counts = if (connectorOn) "$onCount of ${allTools.size} on" else "Off",
            on = connectorOn,
            onSwitch = { viewModel.setConnectorOn(connector.id, it) },
            unmet = allTools.flatMap { it.spec.needs }.toSet().filterNot(isMet),
            setUp = setUp,
          )
          tools.forEach { tool ->
            HorizontalDivider(color = harness.line)
            ToolRow(
              viewModel = viewModel,
              tool = tool,
              config = configs[tool.spec.name] ?: ToolConfig(),
              enabled = connectorOn,
              developer = developer,
              onEdit = null,
            )
          }
        }
      }
    }
  }

  if (addingKit) {
    val packs = remember { viewModel.examplePacks() }
    AlertDialog(
      onDismissRequest = { addingKit = false },
      title = { Text("Starter kits") },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Ready-made actions for one app or job. They're added switched off; check each, then switch it on.", fontSize = 13.sp)
          packs.forEach { pack ->
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(Modifier.weight(1f)) {
                Text(pack.name, fontWeight = FontWeight.SemiBold)
                if (pack.apps.any(viewModel::appInstalled)) Text("For an app on this phone", fontSize = 12.sp, color = harness.good)
                Text(pack.about, fontSize = 12.sp, lineHeight = 16.sp, color = harness.ink2)
              }
              TextButton(onClick = {
                packMessage = viewModel.importPack(pack)
                addingKit = false
              }) { Text("Add") }
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { addingKit = false }) { Text("Close") } },
    )
  }
  val kind = making
  if (kind != null || editing != null) {
    ToolEditor(
      viewModel = viewModel,
      start = editing,
      startKind = kind ?: editing?.action ?: CustomAction.INTENT,
      isNew = editing == null,
      onClose = {
        making = null
        editing = null
      },
    )
  }
}

@Composable
private fun ToolRow(
  viewModel: CompanionViewModel,
  tool: Tool,
  config: ToolConfig,
  enabled: Boolean,
  developer: Boolean,
  onEdit: (() -> Unit)?,
  steps: List<WorkflowStep> = emptyList(),
) {
  var open by rememberSaveable(tool.spec.name) { mutableStateOf(false) }
  var confirmDelete by remember { mutableStateOf(false) }
  val description = config.description ?: tool.spec.description
  Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      val on = config.isOn(tool.spec)
      Tile(icon = HarnessIcons.Tool, bg = if (on && enabled) harness.accentSoft else harness.free, fg = if (on && enabled) harness.accent else harness.ink2)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(tool.spec.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace, color = harness.ink)
        Text(description, fontSize = 12.sp, lineHeight = 17.sp, color = harness.ink2, maxLines = if (open) Int.MAX_VALUE else 2)
      }
      Switch(checked = on, onCheckedChange = { viewModel.setToolOn(tool.spec.name, it) }, enabled = enabled)
    }
    if (!open) return@Column
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(riskWords(tool.spec.risk), style = MaterialTheme.typography.labelMedium)
      if (steps.isNotEmpty()) {
        Text("Steps, in order:", style = MaterialTheme.typography.labelMedium)
        steps.forEachIndexed { index, step ->
          Text("${index + 1}. ${Workflows.formatStep(step)}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        }
      }
      if (tool.spec.params.isEmpty()) {
        Text("Takes no values.", style = MaterialTheme.typography.bodySmall)
      } else {
        tool.spec.params.forEach { param ->
          val choices = if (param.choices.isEmpty()) "" else " One of: ${param.choices.joinToString()}."
          Text(
            "${param.name}${if (param.required) "" else " (optional)"}: ${param.description}$choices",
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Ask me before it runs", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = config.asksFirst(tool.spec), onCheckedChange = { viewModel.setToolAskFirst(tool.spec.name, it) })
      }
      if (developer) DescriptionEditor(viewModel, tool, config)
      TryTool(viewModel, tool)
      if (onEdit != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onEdit) { Text("Edit") }
          OutlinedButton(onClick = { confirmDelete = true }) { Text("Delete") }
        }
      }
    }
  }
  if (confirmDelete) {
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("Delete ${tool.spec.name}?") },
      text = { Text(error ?: "The model won't be able to use it any more. This can't be undone.") },
      confirmButton = {
        TextButton(onClick = {
          error = viewModel.deleteCustomTool(tool.spec.name)
          if (error == null) confirmDelete = false
        }) { Text("Delete") }
      },
      dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
  }
}

private fun riskWords(risk: Risk): String = when (risk) {
  Risk.READ -> "Only reads: it runs straight away."
  Risk.CHANGE -> "Changes something on the phone."
  Risk.DANGER -> "Can't be undone: it asks you first, unless you switched asking off in Settings."
}

@Composable
private fun DescriptionEditor(viewModel: CompanionViewModel, tool: Tool, config: ToolConfig) {
  val builtIn = remember(tool.spec.name) { viewModel.connectors.all.flatMap { it.tools }.first { it.spec.name == tool.spec.name }.spec.description }
  var text by rememberSaveable(tool.spec.name, config.description) { mutableStateOf(config.description ?: builtIn) }
  OutlinedTextField(
    value = text,
    onValueChange = { text = it },
    label = { Text("What the model reads (developer)") },
    modifier = Modifier.fillMaxWidth(),
  )
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    FilledTonalButton(
      onClick = { viewModel.setToolDescription(tool.spec.name, text.trim().takeIf { it.isNotEmpty() && it != builtIn }) },
    ) { Text("Save") }
    if (config.description != null) {
      OutlinedButton(onClick = { viewModel.setToolDescription(tool.spec.name, null) }) { Text("Reset") }
    }
  }
}

/** Fields for the tool's values and a button that runs it now, with the same checks as when the model uses it. */
@Composable
private fun TryTool(viewModel: CompanionViewModel, tool: Tool) {
  val scope = rememberCoroutineScope()
  val values = remember(tool.spec.name) { mutableStateMapOf<String, String>() }
  var result by remember(tool.spec.name) { mutableStateOf<String?>(null) }
  var running by remember { mutableStateOf(false) }
  tool.spec.params.forEach { param ->
    OutlinedTextField(
      value = values[param.name].orEmpty(),
      onValueChange = { values[param.name] = it },
      label = { Text(param.name) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
  }
  OutlinedButton(
    enabled = !running,
    onClick = {
      running = true
      scope.launch {
        result = viewModel.tryTool(tool, values.toMap())
        running = false
      }
    },
  ) { Text(if (running) "Running…" else "Try it now") }
  ApprovalBar(viewModel)
  result?.let { SelectionContainer { Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) } }
}

@Composable
private fun ApprovalBar(viewModel: CompanionViewModel) {
  val approval by viewModel.approvals.pending.collectAsStateWithLifecycle()
  approval?.let { request ->
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
      Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(request.question, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { viewModel.answerApproval(request.id, false) }) { Text("Don't") }
          Button(onClick = { viewModel.answerApproval(request.id, true) }) { Text("Allow") }
        }
      }
    }
  }
}

private class ParamField(name: String, description: String) {
  var name by mutableStateOf(name)
  var description by mutableStateOf(description)
  fun toParam() = CustomParam(name.trim(), description.trim())
}

/** Makes a new tool or edits [start]: by hand, or from a draft the model writes from a plain description. */
@Composable
private fun ToolEditor(viewModel: CompanionViewModel, start: CustomTool?, startKind: CustomAction, isNew: Boolean, onClose: () -> Unit) {
  val editingName = if (isNew) null else start?.name
  val brain by viewModel.brain.collectAsStateWithLifecycle()
  val draft by viewModel.draft.collectAsStateWithLifecycle()
  var described by rememberSaveable { mutableStateOf("") }
  var name by rememberSaveable { mutableStateOf(start?.name.orEmpty()) }
  var description by rememberSaveable { mutableStateOf(start?.description.orEmpty()) }
  var action by rememberSaveable { mutableStateOf(start?.action ?: startKind) }
  var template by rememberSaveable { mutableStateOf(start?.template.orEmpty()) }
  var app by rememberSaveable { mutableStateOf(start?.app.orEmpty()) }
  var stepsText by rememberSaveable { mutableStateOf(start?.steps.orEmpty().joinToString("\n", transform = Workflows::formatStep)) }
  val params = remember { mutableStateListOf<ParamField>().apply { start?.params?.forEach { add(ParamField(it.name, it.description)) } } }
  var saveError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(draft) {
    val done = draft as? DraftState.Done ?: return@LaunchedEffect
    name = done.tool.name
    description = done.tool.description
    action = done.tool.action
    template = done.tool.template
    app = done.tool.app
    stepsText = done.tool.steps.joinToString("\n", transform = Workflows::formatStep)
    params.clear()
    done.tool.params.forEach { params.add(ParamField(it.name, it.description)) }
    viewModel.clearDraft()
  }

  val stepLines = stepsText.lines().filter { it.isNotBlank() }
  val stepParse = remember(stepsText) {
    runCatching { stepLines.map(Workflows::parseStep) }
  }
  val steps = stepParse.getOrDefault(emptyList())
  val tool = if (action == CustomAction.WORKFLOW) {
    CustomTool(
      name.trim(), description.trim(), action, "",
      Workflows.valuesUsed(steps).map { CustomParam(it, "The ${it.replace('_', ' ')}.") }, app.trim(), steps,
    )
  } else {
    CustomTool(name.trim(), description.trim(), action, template.trim(), params.map { it.toParam() }, app.trim())
  }
  val problems = remember(tool, stepParse) {
    listOfNotNull(stepParse.exceptionOrNull()?.message) + viewModel.customToolProblems(tool, editingName)
  }
  val close = {
    viewModel.clearDraft()
    onClose()
  }

  Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize()) {
      Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          when {
            editingName != null -> "Edit $editingName"
            action == CustomAction.WORKFLOW -> "Make a workflow"
            else -> "Make an action"
          },
          style = MaterialTheme.typography.titleLarge,
        )
        Text(
          "An action does one thing: a shell command, a link, an intent to another app, or a Termux command. A workflow " +
            "runs steps in order, each a built-in tool or another action. The model reads the name and description to " +
            "decide when to use it, and fills in each {value}.",
          style = MaterialTheme.typography.bodySmall,
        )

        SectionTitle("Let the model draft it", "Say what it should do. Check the draft before saving: small models make mistakes.")
        OutlinedTextField(
          value = described,
          onValueChange = { described = it },
          label = { Text("For example: tell me my phone's IP address") },
          modifier = Modifier.fillMaxWidth(),
        )
        FilledTonalButton(
          onClick = { viewModel.draftTool(described) },
          enabled = described.isNotBlank() && brain is BrainState.Ready && draft != DraftState.Working,
        ) { Text("Draft it") }
        when (val state = draft) {
          DraftState.Working -> LinearProgressIndicator(Modifier.fillMaxWidth())
          is DraftState.Failed -> Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          else -> if (brain !is BrainState.Ready) Text("Load a model in the Models tab to draft with it.", style = MaterialTheme.typography.bodySmall)
        }

        SectionTitle(if (action == CustomAction.WORKFLOW) "The workflow" else "The action")
        OutlinedTextField(name, { name = it }, label = { Text("Name, like wifi_ip") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(app, { app = it }, label = { Text("App it's for, like Keep (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
          description,
          { description = it },
          label = { Text("What it does (the model reads this)") },
          modifier = Modifier.fillMaxWidth(),
        )
        CustomAction.entries.forEach { choice ->
          Row(Modifier.fillMaxWidth().clickable { action = choice }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = action == choice, onClick = { action = choice })
            Text(
              when (choice) {
                CustomAction.SHELL -> "Runs a shell command (needs Shizuku)"
                CustomAction.LINK -> "Opens a link or app link"
                CustomAction.INTENT -> "Sends an intent to another app"
                CustomAction.TERMUX -> "Runs a command in Termux (bash, python, curl)"
                CustomAction.WORKFLOW -> "Runs steps in order (a workflow)"
              },
            )
          }
        }
        if (action == CustomAction.WORKFLOW) {
          OutlinedTextField(
            stepsText,
            { stepsText = it },
            label = { Text("Steps, one per line: tool key=value key=value") },
            supportingText = {
              Text("Like: files action=read path=Documents/{day}.md. Use {step1} for an earlier step's result, {today} for the date.")
            },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
          )
          if (tool.params.isNotEmpty()) {
            Text("Values the model fills in: ${tool.params.joinToString { it.name }}", style = MaterialTheme.typography.bodySmall)
          }
        }
        if (action != CustomAction.WORKFLOW) OutlinedTextField(
          template,
          { template = it },
          label = {
            Text(
              when (action) {
                CustomAction.SHELL -> "Command, like settings get global {name}"
                CustomAction.LINK -> "Link, like https://example.com/search?q={query}"
                CustomAction.INTENT -> "Intent, like intent:#Intent;action=android.intent.action.SEND;type=text/plain;S.android.intent.extra.TEXT={text};package=com.google.android.keep;end"
                CustomAction.TERMUX -> "Command, like curl -s wttr.in/{city}?format=3"
                CustomAction.WORKFLOW -> ""
              },
            )
          },
          modifier = Modifier.fillMaxWidth(),
        )
        if (action != CustomAction.WORKFLOW) Text("Values the model fills in", style = MaterialTheme.typography.titleSmall)
        if (action != CustomAction.WORKFLOW) params.forEachIndexed { index, field ->
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(field.name, { field.name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(0.4f))
            OutlinedTextField(field.description, { field.description = it }, label = { Text("What it is") }, modifier = Modifier.weight(0.6f))
          }
          TextButton(onClick = { params.removeAt(index) }) { Text("Remove ${field.name.ifBlank { "this value" }}") }
        }
        if (action != CustomAction.WORKFLOW) {
          TextButton(onClick = { params.add(ParamField("", "")) }, enabled = params.size < 5) { Text("Add a value") }
        }

        problems.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (problems.isEmpty()) {
          Text("Try it before saving:", style = MaterialTheme.typography.titleSmall)
          TryTool(viewModel, viewModel.toolFor(tool))
        }
        saveError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TextButton(onClick = close) { Text("Cancel") }
          Button(
            enabled = problems.isEmpty(),
            onClick = {
              saveError = viewModel.saveCustomTool(tool, editingName)
              if (saveError == null) close()
            },
          ) { Text("Save") }
        }
      }
    }
  }
}

@Composable
private fun ConnectorHeader(
  title: String,
  description: String,
  counts: String,
  on: Boolean,
  onSwitch: (Boolean) -> Unit,
  unmet: List<Need>,
  setUp: (Need) -> Unit,
  switchable: Boolean = true,
) {
  Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = harness.ink)
        Text(counts, fontSize = 12.sp, color = harness.ink2)
      }
      if (switchable) Switch(checked = on, onCheckedChange = onSwitch)
    }
    if (description.isNotBlank()) Text(description, fontSize = 12.sp, lineHeight = 17.sp, color = harness.ink2)
    if (on) {
      unmet.forEach { need ->
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Some tools: ${need.missing.replaceFirstChar { it.lowercase() }}", Modifier.weight(1f), fontSize = 12.sp, color = harness.heavy)
          TextButton(onClick = { setUp(need) }) { Text("Set up") }
        }
      }
    }
  }
}
