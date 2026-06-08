package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.AttachedFile
import com.example.api.WebVerificationResult
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChecklistItem
import com.example.data.ClientAnalysis
import com.example.ui.AppViewModel
import com.example.ui.theme.*

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("main_screen")
                ) { innerPadding ->
                    DocumentValidatorApp(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentValidatorApp(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Live state bindings
    val clientName by viewModel.currentClientName.collectAsStateWithLifecycle()
    val clientType by viewModel.currentClientType.collectAsStateWithLifecycle()
    val items by viewModel.checklistItems.collectAsStateWithLifecycle()
    val exceptionsComments by viewModel.exceptionsComments.collectAsStateWithLifecycle()
    val hasException by viewModel.hasExceptionFlag.collectAsStateWithLifecycle()
    val rawInputText by viewModel.rawInputText.collectAsStateWithLifecycle()
    val generatedReport by viewModel.generatedReport.collectAsStateWithLifecycle()
    val activeId by viewModel.currentAnalysisId.collectAsStateWithLifecycle()
    val allAnalysisList by viewModel.allAnalysis.collectAsStateWithLifecycle()
    val attachedFiles by viewModel.attachedFiles.collectAsStateWithLifecycle()
    
    val isVerifyingWeb by viewModel.isVerifyingWeb.collectAsStateWithLifecycle()
    val webVerificationItemName by viewModel.webVerificationItemName.collectAsStateWithLifecycle()
    val activeWebResult by viewModel.activeWebResult.collectAsStateWithLifecycle()
    
    val isAnalyzing by viewModel.isAnalyzing.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val analysisError by viewModel.analysisError.collectAsStateWithLifecycle()

    var showHistoryDialog by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(0) } // 0 = Checklist / Input, 1 = Relatório Gerado
    var cameraSimulatingItem by remember { mutableStateOf<ChecklistItem?>(null) } // Camera testing simulated popup
    var showDownloadPcDialog by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        uris.forEach { uri ->
            var name = "arquivo_anexado.bin"
            var sizeBytes = 0L
            try {
                val cursor = context.contentResolver.query(uri, null, null, null, null)
                cursor?.use {
                    if (it.moveToFirst()) {
                        val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = it.getColumnIndex(android.provider.OpenableColumns.SIZE)
                        if (nameIndex != -1) name = it.getString(nameIndex)
                        if (sizeIndex != -1) sizeBytes = it.getLong(sizeIndex)
                    }
                }
            } catch (e: Exception) {
                // fallback
            }
            val sizeStr = if (sizeBytes > 0) "${sizeBytes / 1024} KB" else "Desconhecido"
            val ext = name.substringAfterLast('.', "").lowercase()
            val type = when (ext) {
                "pdf" -> "pdf"
                "jpg", "jpeg", "png", "webp" -> "image"
                else -> "other"
            }
            viewModel.addAttachedFile(name, sizeStr, type, uri.toString())
        }
        if (uris.isNotEmpty()) {
            Toast.makeText(context, "${uris.size} arquivo(s) anexado(s) com sucesso!", Toast.LENGTH_SHORT).show()
        }
    }

    // Quick helper to write mock customer strings for demo
    val triggerQuickTestText: (String) -> Unit = { phrase ->
        keyboardController?.hide()
        viewModel.runTextDetections(phrase)
        Toast.makeText(context, "Análise carregada para: \"$phrase\"", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(analysisError) {
        analysisError?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 750.dp)
                .fillMaxWidth()
        ) {
        // --- 1. Custom Visual Portal App Header ---
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Verification Badge",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Validador Doc",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = FontFamily.SansSerif
                            )
                        }
                        Text(
                            text = "Análise inteligente e gestão de exceções",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { showDownloadPcDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .padding(end = 6.dp)
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Baixar para PC", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        IconButton(
                            onClick = { showHistoryDialog = true },
                            modifier = Modifier
                                .testTag("btn_history")
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    CircleShape
                                )
                                .size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.List,
                                contentDescription = "Ver histórico",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = {
                                viewModel.startNewAnalysis()
                                Toast.makeText(context, "Nova análise iniciada!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .testTag("btn_new_analysis")
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    CircleShape
                                )
                                .size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Limpar formulário",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // --- Summary Status Tags / Grid ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val approvedCount = items.count { it.status == "APPROVED_VISIBLE" }
                    val blurryCount = items.count { it.status == "BLURRY" }
                    val pendingCount = items.count { it.status == "PENDING" }
                    val exceptionCount = items.count { it.status == "EXCEPTION" }

                    SummaryBadge(
                        label = "Nítidos: $approvedCount",
                        color = ColorApprovedGreen,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadge(
                        label = "Embaçados: $blurryCount",
                        color = ColorBlurryRed,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadge(
                        label = "Pendente: $pendingCount",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        modifier = Modifier.weight(1f)
                    )
                    if (hasException) {
                        SummaryBadge(
                            label = "Exceção: $exceptionCount",
                            color = ColorWarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // --- Tab Selection Bar ---
        TabRow(
            selectedTabIndex = activeTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Análise & Itens", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                },
                modifier = Modifier.testTag("tab_edit")
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Relatório Gerado", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        if (generatedReport.isNotEmpty()) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp)
                            ) { Text("Pronto", color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                },
                modifier = Modifier.testTag("tab_report")
            )
        }

        // --- Progressive Progress Indicators ---
        if (isAnalyzing || isSaving) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
            )
        }

        // --- Main Screen Content Layout ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            if (activeTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // --- SECTION A: CONSOLE DE TEXTO INTELIGENTE ---
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Terminal de Importação Textual",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Cole o texto enviado pelo cliente. O sistema detectará automaticamente a categoria do atendimento, os documentos enviados/embaçados e as exceções.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )

                                OutlinedTextField(
                                    value = rawInputText,
                                    onValueChange = { viewModel.rawInputText.value = it },
                                    label = { Text("Texto do cliente (" + "Ex: cliente emprestimo...)") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                        .testTag("field_raw_input"),
                                    textStyle = TextStyle(fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                                    maxLines = 5,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                                    )
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // --- File / Doc Upload controls ---
                                Text(
                                    text = "Arquivos de Documentos (PDF, JPG, PNG):",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))

                                Button(
                                    onClick = { filePickerLauncher.launch("*/*") },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .testTag("btn_attach_files")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Anexar Arquivo Real", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = "Simuladores Rápidos para Teste de Foto:",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.height(2.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            viewModel.addAttachedFile("holerite_junho_2026.pdf", "340 KB", "pdf", "")
                                            Toast.makeText(context, "Simulado arquivo holerite anexado!", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                    ) {
                                        Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(11.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("+ Holerite (PDF)", fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                                    }

                                    Button(
                                        onClick = {
                                            viewModel.addAttachedFile("documento_identidade_rg.jpg", "1.1 MB", "image", "")
                                            Toast.makeText(context, "Simulado arquivo RG anexado!", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(11.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("+ RG (JPG)", fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                                    }

                                    Button(
                                        onClick = {
                                            viewModel.addAttachedFile("foto_frente_casa.jpg", "840 KB", "image", "")
                                            Toast.makeText(context, "Simulado foto da frente de casa anexada!", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                    ) {
                                        Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(11.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("+ Casa (JPG)", fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                if (attachedFiles.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f),
                                                RoundedCornerShape(8.dp)
                                            )
                                            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                                            .padding(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        attachedFiles.forEach { file ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        imageVector = if (file.type == "pdf") Icons.Default.List else Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        tint = if (file.type == "pdf") MaterialTheme.colorScheme.primary else ColorApprovedGreen,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Column {
                                                        Text(
                                                            text = file.name,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "Tamanho: ${file.size} • Tipo: ${file.type.uppercase()}",
                                                            fontSize = 9.sp,
                                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                                        )
                                                    }
                                                }
                                                IconButton(
                                                    onClick = { 
                                                        viewModel.removeAttachedFile(file)
                                                        Toast.makeText(context, "Anexo de arquivo removido!", Toast.LENGTH_SHORT).show()
                                                    },
                                                    modifier = Modifier.size(24.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Remover arquivo",
                                                        tint = ColorBlurryRed,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (rawInputText.isNotBlank() || attachedFiles.isNotEmpty()) {
                                                keyboardController?.hide()
                                                if (rawInputText.isNotBlank()) {
                                                    viewModel.runTextDetections(rawInputText)
                                                } else {
                                                    viewModel.runTextDetections("Arquivos anexados pelo cliente.")
                                                }
                                            } else {
                                                Toast.makeText(context, "Digite ou anexe arquivos primeiro!", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("btn_run_analysis_action"),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Analisar Texto & Arquivos", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Clique rápido para simular exemplos:",
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.height(6.dp))

                                // Visual Pills for Quick Setup Demos
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    QuickTestChip(
                                        text = "Empréstimo (Completo)",
                                        onClick = {
                                            triggerQuickTestText(
                                                "cliente emprestimo João da Silva\ntodos os documentos ok, holerite visivel, cpf ok, foto da tv visivel, 2 contatos de referencia ok, rgs legiveis, comprovante endereço ok"
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    QuickTestChip(
                                        text = "Móveis Blurry",
                                        onClick = {
                                            triggerQuickTestText(
                                                "cliente moveis Mariana de Souza\ncomprovante residência embaçado e holerite embaçado. Restante visível."
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    QuickTestChip(
                                        text = "MEI com Exceção",
                                        onClick = {
                                            triggerQuickTestText(
                                                "VITORIA SANTOS ANUNCIACAO/ MOVEIS marcio autorizou liberar mesmo sendo autonoma comprovou renda, trabalha em casa de família sendo enfermeira, passou o numero da colega de trabalho, mandou o video trabalhando."
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    QuickTestChip(
                                        text = "Aposentado Móveis",
                                        onClick = {
                                            triggerQuickTestText(
                                                "cliente aposentado moveis Severino Barbosa\nExtrato INSS visível, sem empréstimo consignado, comprovante endereço visível"
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // --- SECTION B: CADASTRO DO CLIENTE ---
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Cadastro e Prioridade do Processo",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = clientName,
                                    onValueChange = { viewModel.currentClientName.value = it },
                                    label = { Text("Nome Completo do Cliente") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("field_client_name"),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary
                                    )
                                )

                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Selecione o Tipo de Atendimento:",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(4.dp))

                                // Flexbox-like categories selector layout
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ProcessChip(
                                            label = "Antigo Empréstimo",
                                            selected = clientType == "ANTIGO_EMPRESTIMO",
                                            onClick = { viewModel.setClientType("ANTIGO_EMPRESTIMO") },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ProcessChip(
                                            label = "Novo Empréstimo",
                                            selected = clientType == "NOVO_EMPRESTIMO",
                                            onClick = { viewModel.setClientType("NOVO_EMPRESTIMO") },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ProcessChip(
                                            label = "Cliente Móveis",
                                            selected = clientType == "MOVEIS",
                                            onClick = { viewModel.setClientType("MOVEIS") },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ProcessChip(
                                            label = "Móveis Aposentado",
                                            selected = clientType == "APOSENTADO_MOVEIS",
                                            onClick = { viewModel.setClientType("APOSENTADO_MOVEIS") },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ProcessChip(
                                            label = "Cliente MEI",
                                            selected = clientType == "MEI" || clientType == "MEI_MOVEIS",
                                            onClick = { viewModel.setClientType("MEI") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // --- SECTION C: CONTROLE DE EXCEÇÕES ---
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.5.dp,
                                if (hasException) ColorWarningAmber.copy(alpha = 0.7f) else Color.Transparent
                            ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (hasException) ColorWarningAmber.copy(alpha = 0.04f) else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Star,
                                            contentDescription = null,
                                            tint = if (hasException) ColorWarningAmber else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Condições Especiais / Exceções",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (hasException) ColorWarningAmber else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Switch(
                                        checked = hasException,
                                        onCheckedChange = { viewModel.hasExceptionFlag.value = it },
                                        modifier = Modifier.testTag("switch_has_exception"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = ColorWarningAmber,
                                            checkedTrackColor = ColorWarningAmber.copy(alpha = 0.3f)
                                        )
                                    )
                                }
                                Text(
                                    text = "Marque esta opção para liberar o cliente com exceções autorizadas pela chefia (ex: Marcio liberou autônomo comprovando renda via vídeo).",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )

                                if (hasException) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = exceptionsComments,
                                        onValueChange = { viewModel.exceptionsComments.value = it },
                                        label = { Text("Descreva detalhadamente a exceção") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("field_exception_details"),
                                        maxLines = 4,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = ColorWarningAmber,
                                            unfocusedBorderColor = ColorWarningAmber.copy(alpha = 0.4f)
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // --- SECTION D: CHECKLIST DETALHADA E NITIDEZ ---
                    item {
                        Text(
                            text = "Checklist de Documentos Requeridos",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                        )
                    }

                    // List out each item
                    if (items.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Nenhum item carregado.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            }
                        }
                    } else {
                        items(items) { item ->
                            ChecklistItemRow(
                                item = item,
                                hasGlobalException = hasException,
                                onStatusChange = { newStatus -> viewModel.updateItemStatus(item.name, newStatus) },
                                onNoteChange = { note -> viewModel.updateItemNote(item.name, note) },
                                onSimulateCameraClick = { cameraSimulatingItem = item },
                                isIncomeOrWorkDoc = viewModel.isIncomeOrWorkDoc(item.name),
                                onMonthCheckChange = { isCurrentOrPrev -> viewModel.updateItemMonthVerification(item.name, isCurrentOrPrev) }
                            )
                        }
                    }

                    // Bottom space and auto actions
                    item {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.onGenerateReport()
                                    activeTab = 1 // go to report tab
                                    Toast.makeText(context, "Análise gerada!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("btn_trigger_report"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Gerar Relatório", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    viewModel.saveAnalysisToRoom()
                                    Toast.makeText(context, "Salvo com sucesso!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("btn_save_record"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.AddCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Salvar Histórico", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(30.dp))
                    }
                }
            } else {
                // --- TAB 1: RELATÓRIO DO STATUS ---
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Relatório Oficial de Atendimento",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Row {
                                    // COPY ACTION BUTTON
                                    IconButton(
                                        onClick = {
                                            if (generatedReport.isNotBlank()) {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                val clip = ClipData.newPlainText("Relatório Validador Doc", generatedReport)
                                                clipboard.setPrimaryClip(clip)
                                                Toast.makeText(context, "Copiado para a Área de Transferência!", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "Gere o relatório primeiro!", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.testTag("btn_copy_report")
                                    ) {
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = "Copiar relatório",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    // SAVE ACTION BUTTON IN TAB 1 OVERVIEW
                                    IconButton(
                                        onClick = {
                                            viewModel.saveAnalysisToRoom()
                                            Toast.makeText(context, "Análise gravada no histórico!", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.testTag("btn_save_report_tab")
                                    ) {
                                        Icon(
                                            Icons.Default.Done,
                                            contentDescription = "Salvar no banco",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            Divider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                            if (generatedReport.isBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Relatório em branco ou pendente.",
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Button(
                                            onClick = { viewModel.onGenerateReport() },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                        ) {
                                            Text("Gerar Relatório Agora")
                                        }
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) {
                                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                                        item {
                                            // Render Markdown style raw text gracefully
                                            Text(
                                                text = generatedReport,
                                                fontSize = 13.sp,
                                                fontFamily = FontFamily.SansSerif,
                                                lineHeight = 20.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Disclaimer about API / key safety in APK export
                    Text(
                        text = "Aviso de Segurança: Chaves de API configuradas no AI Studio são encriptadas de forma segura nas requisições do sistema.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }

    // --- DIALOG PC DOWNLOAD: INSTRUÇÕES RÁPIDAS PARA BAIXAR NO COMPUTADOR ---
    if (showDownloadPcDialog) {
        Dialog(onDismissRequest = { showDownloadPcDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .testTag("download_pc_dialog"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape)
                            .padding(8.dp)
                    )
                    
                    Spacer(modifier = Modifier.height(10.dp))
                    
                    Text(
                        text = "Instalar no seu Computador",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    Text(
                        text = "Como rodar o aplicativo de forma direta e nativa no seu PC sem complicação!",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Step Cards
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Pass 1
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("1", color = MaterialTheme.colorScheme.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Baixar o APK Gerado", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text("No menu superior direito (ícone de engrenagem ou opções) da plataforma do AI Studio, clique em baixar o arquivo APK ou ZIP completo.", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                                }
                            }
                        }
                        
                        // Pass 2
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("2", color = MaterialTheme.colorScheme.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Rodar no Emulador", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text("Instale qualquer simulador leve de Android no seu PC (ex: BlueStacks, LDPlayer ou Nox). É de graça e leva menos de 2 minutos.", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                                }
                            }
                        }
                        
                        // Pass 3
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("3", color = MaterialTheme.colorScheme.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Arrastar e Instalar", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text("Basta arrastar o arquivo APK baixado para dentro do emulador. O app instala num piscar de olhos e você já pode usar!", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(14.dp))
                    
                    Button(
                        onClick = { showDownloadPcDialog = false },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Entendido! Voltar ao ValidarDoc", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    // --- DIALOG A: HISTÓRICO DE ANÁLISES SALVAS DO ROOM ---
    if (showHistoryDialog) {
        Dialog(onDismissRequest = { showHistoryDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f)
                    .testTag("history_dialog_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.List, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Histórico de Clientes",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { showHistoryDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar")
                        }
                    }

                    Divider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                    var selectedCategoryTab by remember { mutableStateOf("TODOS") }
                    val categoriesList = listOf(
                        "TODOS" to "Todos",
                        "ANTIGO_EMPRESTIMO" to "Antigo Empr.",
                        "NOVO_EMPRESTIMO" to "Novo Empr.",
                        "MOVEIS" to "Móveis",
                        "APOSENTADO_MOVEIS" to "Móveis Apos.",
                        "MEI" to "MEI"
                    )

                    androidx.compose.foundation.lazy.LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(categoriesList) { (key, label) ->
                            val isSel = selectedCategoryTab == key
                            val bg = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                            val tc = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            val borderCol = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                            
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bg)
                                    .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                                    .clickable { selectedCategoryTab = key }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                    color = tc
                                )
                            }
                        }
                    }

                    val filteredRecords = if (selectedCategoryTab == "TODOS") {
                        allAnalysisList
                    } else {
                        allAnalysisList.filter { it.clientType == selectedCategoryTab }
                    }

                    Divider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))

                    if (allAnalysisList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Nenhum histórico de validações salvo.",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                fontSize = 13.sp
                            )
                        }
                    } else if (filteredRecords.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Nenhum cliente nesta categoria.",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredRecords) { record ->
                                HistoryRecordRow(
                                    record = record,
                                    onLoad = {
                                        viewModel.loadAnalysis(record)
                                        showHistoryDialog = false
                                        Toast.makeText(context, "Análise de ${record.clientName} carregada!", Toast.LENGTH_SHORT).show()
                                    },
                                    onDelete = {
                                        viewModel.deleteAnalysisRecord(record)
                                        Toast.makeText(context, "Removido do histórico!", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- DIALOG B: CÂMERA SCANNER RE-CHECK NITIDEZ & VERIFICAÇÃO IA/WEB ---
    cameraSimulatingItem?.let { item ->
        Dialog(onDismissRequest = { cameraSimulatingItem = null }) {
            var dialogTab by remember { mutableStateOf(0) } // 0 = Câmera, 1 = IA & Varredura Web

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("camera_simulation_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Central de Verificação IA & Web",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.name,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Tab selector controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (dialogTab == 0) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { dialogTab = 0 }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Foto / Câmera",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (dialogTab == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (dialogTab == 1) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { dialogTab = 1 }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = null,
                                    tint = if (dialogTab == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "IA & Consulta Web",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dialogTab == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (dialogTab == 0) {
                        // Simulated Camera Frame with beautiful graphic
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Aponte a câmera física do aparelho para o papel do documento",
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.updateItemStatus(item.name, "APPROVED_VISIBLE")
                                    cameraSimulatingItem = null
                                    Toast.makeText(context, "${item.name}: Aprovado com Foto Nítida!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_sim_camera_clear"),
                                colors = ButtonDefaults.buttonColors(containerColor = ColorApprovedGreen),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Foto Nítida", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    viewModel.updateItemStatus(item.name, "BLURRY")
                                    cameraSimulatingItem = null
                                    Toast.makeText(context, "${item.name}: Reprovado por foto Embaçada/Ilegível!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_sim_camera_blurry"),
                                colors = ButtonDefaults.buttonColors(containerColor = ColorBlurryRed),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Embaçado", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        // --- IA & WEB TAB WORKFLOW ---
                        if (!isVerifyingWeb && activeWebResult == null) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.03f)),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            "Buscador & Auditor Digital",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            "Audita automaticamente a foto ou o documento cruzando dados via Gemini AI direto na Web, Google Maps 3D Street View ou Receita Federal para comprovar fidedignidade e evitar adulterações eletrônicas secundárias.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                            lineHeight = 15.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = { viewModel.verifyItemWithIaAndWeb(item.name) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Executar Varredura Web & IA", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else if (isVerifyingWeb) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    "Efetuando consultas e cruzamentos...",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f), RoundedCornerShape(8.dp))
                                        .padding(12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ColorApprovedGreen, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Buscando integridade estrutural...", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ColorApprovedGreen, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Cruzando geolocalização & fachadas no Maps...", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Gerando laudo antifraude via Gemini API...", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        } else if (activeWebResult != null) {
                            val result = activeWebResult!!
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (result.verified) Icons.Default.CheckCircle else Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = if (result.verified) ColorApprovedGreen else ColorBlurryRed,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Status: ${result.crossCheckStatus}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (result.verified) ColorApprovedGreen else ColorBlurryRed
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            "Confiança: ${result.aiConfidence}%",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f)),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            "Dossiê da Varredura Digital:",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = result.webAnalysisDetails,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                            lineHeight = 15.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Button(
                                    onClick = { cameraSimulatingItem = null },
                                    colors = ButtonDefaults.buttonColors(containerColor = ColorApprovedGreen),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                ) {
                                    Text("Concluir e Aplicar Status", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextButton(onClick = { cameraSimulatingItem = null }) {
                        Text("Fechar Central", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}
}

// --- HELPER COMPOSABLE: SUMMARY COUNTERS BADGE ---
@Composable
fun SummaryBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f))
            .border(BorderStroke(1.dp, color.copy(alpha = 0.3f)), RoundedCornerShape(8.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (color == MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)) MaterialTheme.colorScheme.onSurface else color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// --- HELPER COMPOSABLE: QUICK PHRASE INJECT CHIPS ---
@Composable
fun QuickTestChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            .clickable { onClick() }
            .padding(vertical = 5.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// --- HELPER COMPOSABLE: PROCESS CATEGORIES SELECTION CHIPS ---
@Composable
fun ProcessChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val contentColor = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface
    val borderStroke = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
            .then(if (borderStroke != null) Modifier.border(borderStroke, RoundedCornerShape(10.dp)) else Modifier)
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// --- HELPER COMPOSABLE: DETAILED CHECKLIST ITEM CONTAINER ---
@Composable
fun ChecklistItemRow(
    item: ChecklistItem,
    hasGlobalException: Boolean,
    onStatusChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onSimulateCameraClick: () -> Unit,
    isIncomeOrWorkDoc: Boolean = false,
    onMonthCheckChange: (Boolean) -> Unit = {}
) {
    var expandedNotes by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("checklist_item_${item.name.replace(" ", "_").lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = when (item.status) {
                "APPROVED_VISIBLE" -> ColorApprovedGreen.copy(alpha = 0.04f)
                "BLURRY" -> ColorBlurryRed.copy(alpha = 0.04f)
                "EXCEPTION" -> ColorWarningAmber.copy(alpha = 0.04f)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            1.dp,
            when (item.status) {
                "APPROVED_VISIBLE" -> ColorApprovedGreen.copy(alpha = 0.2f)
                "BLURRY" -> ColorBlurryRed.copy(alpha = 0.3f)
                "EXCEPTION" -> ColorWarningAmber.copy(alpha = 0.3f)
                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            }
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Status icon badge leading
                val statusIcon = @Composable {
                    when (item.status) {
                        "APPROVED_VISIBLE" -> Icon(Icons.Default.CheckCircle, contentDescription = "OK", tint = ColorApprovedGreen, modifier = Modifier.size(22.dp))
                        "BLURRY" -> Icon(Icons.Default.Warning, contentDescription = "Embaçado", tint = ColorBlurryRed, modifier = Modifier.size(22.dp))
                        "EXCEPTION" -> Icon(Icons.Default.Star, contentDescription = "Exceção", tint = ColorWarningAmber, modifier = Modifier.size(22.dp))
                        else -> Icon(Icons.Default.Info, contentDescription = "Pendente", tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), modifier = Modifier.size(22.dp))
                    }
                }

                statusIcon()
                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (item.note.isNotBlank()) {
                        Text(
                            text = "Nota: ${item.note}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Camera Scan button trigger
                IconButton(
                    onClick = onSimulateCameraClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Simular Câmera / Escanear Documento",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isIncomeOrWorkDoc) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (item.isCurrentOrPrevMonth) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                            else ColorBlurryRed.copy(alpha = 0.08f)
                        )
                        .border(
                            1.dp,
                            if (item.isCurrentOrPrevMonth) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            else ColorBlurryRed.copy(alpha = 0.3f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (item.isCurrentOrPrevMonth) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (item.isCurrentOrPrevMonth) MaterialTheme.colorScheme.primary else ColorBlurryRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "Mês atual ou anterior apenas?",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (item.isCurrentOrPrevMonth) "Sim - Documento elegível e no prazo" else "Não - Fora do prazo regulamentar!",
                                fontSize = 9.sp,
                                color = if (item.isCurrentOrPrevMonth) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) else ColorBlurryRed
                            )
                        }
                    }
                    Switch(
                        checked = item.isCurrentOrPrevMonth,
                        onCheckedChange = onMonthCheckChange,
                        modifier = Modifier.scale(0.85f).testTag("switch_month_check_${item.name.replace(" ", "_").lowercase()}"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ColorApprovedGreen,
                            checkedTrackColor = ColorApprovedGreen.copy(alpha = 0.3f),
                            uncheckedThumbColor = ColorBlurryRed,
                            uncheckedTrackColor = ColorBlurryRed.copy(alpha = 0.2f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Option selection Segmented-Control row (Pendente, Visível, Embaçado, Exceção)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusSegmentButton(
                    label = "Pendente",
                    selected = item.status == "PENDING",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    onClick = { onStatusChange("PENDING") },
                    modifier = Modifier.weight(1f)
                )
                StatusSegmentButton(
                    label = "Visível",
                    selected = item.status == "APPROVED_VISIBLE",
                    color = ColorApprovedGreen,
                    onClick = { onStatusChange("APPROVED_VISIBLE") },
                    modifier = Modifier.weight(1f)
                )
                StatusSegmentButton(
                    label = "Embaçado",
                    selected = item.status == "BLURRY",
                    color = ColorBlurryRed,
                    onClick = { onStatusChange("BLURRY") },
                    modifier = Modifier.weight(1f)
                )
                StatusSegmentButton(
                    label = "Exceção",
                    selected = item.status == "EXCEPTION",
                    color = ColorWarningAmber,
                    onClick = { onStatusChange("EXCEPTION") },
                    // Make accessible if global has exception or let it toggle freely
                    modifier = Modifier.weight(1f)
                )
            }

            // Expandable Notes editor row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = if (expandedNotes) "Esconder Observações ▲" else "Adicionar Observações ▼",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { expandedNotes = !expandedNotes }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            if (expandedNotes) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = item.note,
                    onValueChange = onNoteChange,
                    label = { Text("Nota ou observação do documento") },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = 12.sp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
    }
}

// --- HELPER COMPOSABLE: STATUS SELECTOR PILL BUTTON ---
@Composable
fun StatusSegmentButton(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) color.copy(alpha = 0.15f) else Color.Transparent
    val borderCol = if (selected) color else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val textCol = if (selected) color else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    val fontWg = if (selected) FontWeight.Bold else FontWeight.Normal

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(BorderStroke(1.dp, borderCol), RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = fontWg,
            color = textCol,
            maxLines = 1
        )
    }
}

// --- HELPER COMPOSABLE: HISTORY LIST RECORD CARD ---
@Composable
fun HistoryRecordRow(
    record: ClientAnalysis,
    onLoad: () -> Unit,
    onDelete: () -> Unit
) {
    val processLabel = when (record.clientType) {
        "ANTIGO_EMPRESTIMO" -> "Antigo Empréstimo"
        "NOVO_EMPRESTIMO" -> "Novo Empréstimo"
        "MOVEIS" -> "Cliente Móveis"
        "MEI", "MEI_MOVEIS" -> "Cliente MEI"
        "APOSENTADO_MOVEIS" -> "Aposentado Móveis"
        else -> record.clientType
    }

    val recordColor = when (record.finalStatus) {
        "APROVADO" -> ColorApprovedGreen
        "REPROVADO_EMBACADO" -> ColorBlurryRed
        "APROVADO_COM_EXCECAO" -> ColorWarningAmber
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    }

    val recordLabel = when (record.finalStatus) {
        "APROVADO" -> "Aprovado"
        "REPROVADO_EMBACADO" -> "Documento Embaçado"
        "APROVADO_COM_EXCECAO" -> "Com Exceção"
        else -> "Pendente"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.clientName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$processLabel | ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(record.timestamp))}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                
                // Status inline badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(recordColor.copy(alpha = 0.1f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = recordLabel,
                        color = recordColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row {
                IconButton(onClick = onLoad) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Carregar dados",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Remover registro",
                        tint = ColorBlurryRed
                    )
                }
            }
        }
    }
}
