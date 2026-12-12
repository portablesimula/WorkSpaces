package simula.dap;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.eclipse.lsp4j.ClientInfo;
import org.eclipse.lsp4j.DidCloseTextDocumentParams;
import org.eclipse.lsp4j.DidOpenTextDocumentParams;
import org.eclipse.lsp4j.InitializeParams;
import org.eclipse.lsp4j.InitializeResult;
import org.eclipse.lsp4j.TextDocumentIdentifier;
import org.eclipse.lsp4j.TextDocumentItem;
import org.eclipse.lsp4j.TraceValue;

import simula.lsp.DocumentManager;
import simula.lsp.SimulaTextDocumentService;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.exec.SimulaExecutor;
import simula.lsp.utilities.LOG;
import simula.lsp.utilities.LspGlobal;

public class RunDebugManager {

	public static void launch(Map<String, Object> launchArgs) {
        // 1. Extract and validate parameters from client configuration
//        String programPath = (String) launchArgs.get("program");
//        @SuppressWarnings("unchecked")
//		List<String> args = (List<String>) launchArgs.get("args");
        Boolean stopOnEntry = (Boolean) launchArgs.getOrDefault("stopOnEntry", false);
//        String simulaRtsLib = (String) launchArgs.get("simulaRtsLib");

//        launchArgs.put("documentUri", documentUri.toString());
//        launchArgs.put("mode", mode);
        String documentUri = (String) launchArgs.get("documentUri");
//        String mode = (String) launchArgs.get("mode");
        
        DocumentManager documentManager = DocumentManager.getDocumentManager(URI.create(documentUri));
        File sourceFileDir = documentManager.sourceFileDir;
        SimulaCoder.RTOption_USER_DIR = sourceFileDir.getAbsolutePath();
        
        LOG.info("RunDebugManager.launch: DETTE MÅ FORSTÅS OG IMPLEMENTERES");
//        LOG.info("RunDebugManager.launch: programPath: " + programPath);
        LOG.info("RunDebugManager.launch: documentUri:   " + documentUri);
//        LOG.info("RunDebugManager.launch: mode:          " + mode);
        LOG.info("RunDebugManager.launch: stopOnEntry:   " + stopOnEntry);
//        LOG.info("RunDebugManager.launch: simulaRtsLib:  " + simulaRtsLib);
        LOG.info("RunDebugManager.launch: sourceFileDir: " + sourceFileDir);
        
        launchArgs.forEach((key, value) -> {
        	System.out.println(key + ": " + value);
            LOG.info("RunDebugManager.launch: " + key + ": " + value);
            switch(key) {
	            case "verbose":      SimulaExecutor.RTOption_VERBOSE = true; break;
	            case "blockTracing": SimulaExecutor.RTOption_BLOCK_TRACING = true; break;
	            case "gotoTracing":  SimulaExecutor.RTOption_GOTO_TRACING = true; break;
	            case "qpsTracing":   SimulaExecutor.RTOption_QPS_TRACING = true; break;
	            case "smlTracing":   SimulaExecutor.RTOption_SML_TRACING = true; break;
            }
        });

//        DocumentManager.simulaRtsLib = new File(simulaRtsLib);
//        LOG.info("RunDebugManager.launch: DocumentManager.simulaRtsLib: " + DocumentManager.simulaRtsLib);

//        documentManager.doCodingAndGenerateJarfile();
        
        
        LOG.info("RunDebugManager.launch: currentSimCoder: " + documentManager.currentSimCoder);
        LOG.info("RunDebugManager.launch: generatedJarFile: " + documentManager.currentSimCoder.generatedJarFile);
        
        if(documentManager.currentSimCoder.generatedJarFile == null)
        	throw new RuntimeException("Missing generatedJarFile, can't run: currentSimCoder: " + documentManager.currentSimCoder);
        
        SimulaExecutor.doRunGenerateJarfile(documentManager, true);
	}
	
	/// Called from SimulaLanguageServer.main when option: --debugRun
	/// Otherwise: Not used
	public static void doOpen(String documentUri) {
		// Remove time, date, and headers from Logger output.
		System.setProperty("java.util.logging.SimpleFormatter.format", "%4$s: %5$s%n");

//		// Parse runtime arguments.
//		String[] args = argv.toArray(new String[0]);
//		Option.decodeArguments(args);

		// Start SimulaLanguageServer and Connect
		LspGlobal.initiate();
		LspGlobal.INLINE_CONNECTED = true;
//		Util.println("TestBatchLauncher.run: before CoreGlobal.simulaLanguageServer.connect");
		LspGlobal.simulaLanguageServer.connect(new TestBatchClient());
			
		// Initialize SimulaLanguageServer
//		ClientCapabilities capabilities = null;
		ClientInfo clientInfo = new ClientInfo("SimulaEditor");
		String trace = TraceValue.Off;      // No Tracing
//		String trace = TraceValue.Messages; // Single message trace
//		String trace = TraceValue.Verbose;  // Full systematic trace

		InitializeParams initializeParams = new InitializeParams();
//		initializeParams.setCapabilities(capabilities);
		initializeParams.setClientInfo(clientInfo);
		initializeParams.setTrace(trace);
		@SuppressWarnings("unused")
		InitializeResult result = LspGlobal.simulaLanguageServer.initialize_local(initializeParams);
			
//		SimulaCoreInitialize.initiate(argv);
		
//		String documentUri = documentUri;
		int version = 1;
		try {
			String content = Files.readString(Path.of(documentUri));
			SimulaTextDocumentService simulaTextDocumentService = LspGlobal.getSimulaTextDocumentService();
			TextDocumentItem textDocument = new TextDocumentItem(documentUri, "Simula", version, content);

			DidOpenTextDocumentParams params = new DidOpenTextDocumentParams();
			params.setTextDocument(textDocument);
//			IO.println("SourceModule.doOpenSimulaModule: " + params);
			simulaTextDocumentService.didOpen(params);
		} catch (IOException e) {
			e.printStackTrace();
		}

	}

	public static void doClose(String documentUri) {
		SimulaTextDocumentService simulaTextDocumentService = LspGlobal.getSimulaTextDocumentService();
		TextDocumentIdentifier textDocument = new TextDocumentIdentifier(documentUri);
		DidCloseTextDocumentParams params = new DidCloseTextDocumentParams(textDocument);		
		simulaTextDocumentService.didClose(params);
	}

}
