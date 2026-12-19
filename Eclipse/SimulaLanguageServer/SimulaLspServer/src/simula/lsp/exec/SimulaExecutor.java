package simula.lsp.exec;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Vector;

import org.eclipse.lsp4j.ClientInfo;
import org.eclipse.lsp4j.DidCloseTextDocumentParams;
import org.eclipse.lsp4j.DidOpenTextDocumentParams;
import org.eclipse.lsp4j.InitializeParams;
import org.eclipse.lsp4j.InitializeResult;
import org.eclipse.lsp4j.TextDocumentIdentifier;
import org.eclipse.lsp4j.TextDocumentItem;
import org.eclipse.lsp4j.TraceValue;

import simula.dap.TestBatchClient;
import simula.lsp.LspDocument;
import simula.lsp.DocumentSet;
import simula.lsp.SimulaTextDocumentService;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.coder.JarFileBuilder;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.statement.ProgramModule;
import simula.lsp.utilities.LOG;
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

public class SimulaExecutor {

    /// Add Runtime options to the argument vector.
    /// @param args the argument vector
	public static void addRTArguments(Vector<String> args) {
		if(Option.rts.VERBOSE) args.add("-verbose");
		if(Option.rts.BLOCK_TRACING) args.add("-blockTracing");
		if(Option.rts.GOTO_TRACING) args.add("-gotoTracing");
		if(Option.rts.QPS_TRACING) args.add("-qpsTracing");
		if(Option.rts.SML_TRACING) args.add("-smlTracing");
	}

	// ***************************************************************
	// *** Run generated .jar File
	// ***************************************************************

	/// Called from:
	/// - SimulaWorkspaceService.doRun
	/// - SimulaExecutor.doCodeAndGenerateJarfile
	public static void doRunGenerateJarfile(final LspDocument lspDocument, final List<?> args, final boolean join) {
    	ProgramModule programModule = lspDocument.getSyntaxTree();
		Util.println("SimulaExecutor.doCodeAndGenerateJarfile: programModule: " + programModule);
		for(int i=0;i<args.size();i++) {
			String key = args.get(i).toString();
            setRuntimeOption(key, true);			
		}
		
    	if(programModule.isExecutable()) {
    		SimulaExecutor.doRunGeneratedJar(lspDocument.currentSimCoder, join);
    	}
	}
	
	private static void setRuntimeOption(String key, boolean value) {
//		Util.println("SimulaExecutor.setRuntimeOption: key=" + key + ", value=" + value);
        switch(key) {
	        case "verbose":      Option.rts.VERBOSE = value; break;
	        case "blockTracing": Option.rts.BLOCK_TRACING = value; break;
	        case "gotoTracing":  Option.rts.GOTO_TRACING = value; break;
	        case "qpsTracing":   Option.rts.QPS_TRACING = value; break;
	        case "smlTracing":   Option.rts.SML_TRACING = value; break;
	    }
	}

	/// Called from RunDebugManager.launch.
	public static void doRunGenerateJarfile(final LspDocument lspDocument, final Map<String, Object> launchArgs, final boolean join) {
        Boolean stopOnEntry = (Boolean) launchArgs.getOrDefault("stopOnEntry", false);
        File sourceFileDir = lspDocument.sourceFileDir;
        SimulaCoder.RTOption_USER_DIR = sourceFileDir.getAbsolutePath();
        launchArgs.forEach((key, value) -> {
        	System.out.println(key + ": " + value);
            LOG.info("SimulaExecutor.doRunGenerateJarfile: " + key + ": " + value);
            setRuntimeOption(key, true);			
        });
		
        LOG.info("SimulaExecutor.doRunGenerateJarfile: DETTE MÅ FORSTÅS OG IMPLEMENTERES");
        LOG.info("SimulaExecutor.doRunGenerateJarfile: documentUri:   " + lspDocument.getUri());
        LOG.info("SimulaExecutor.doRunGenerateJarfile: stopOnEntry:   " + stopOnEntry);
        LOG.info("SimulaExecutor.doRunGenerateJarfile: sourceFileDir: " + sourceFileDir);

		ProgramModule programModule = lspDocument.getSyntaxTree();
		Util.println("RunDebugManager.doCodeAndGenerateJarfile: programModule: " + programModule);
    	
    	if(programModule.isExecutable()) {
    		SimulaExecutor.doRunGeneratedJar(lspDocument.currentSimCoder, join);
    	}
	}

	public static void doRunGeneratedJar(final SimulaCoder simCoder, final boolean join) {
		Util.println("doRunGeneratedJar: generatedJarFile="+simCoder.generatedJarFile);

		if(simCoder.generatedJarFile == null)
			throw new RuntimeException("Missing generatedJarFile, can't run: simCoder: " + simCoder);

		Vector<String> cmds = new Vector<String>();
		String jarFile = simCoder.generatedJarFile.toString();
		cmds.add("java");
		if(Option.editorUIScale != null  && !Option.editorUIScale.equals("1")) {
			// java -Dsun.java2d.uiScale=2 -jar application.jar
			String uiScaleOption = "-Dsun.java2d.uiScale=" + Option.editorUIScale;
			cmds.add(uiScaleOption);
		}
		cmds.add("-jar");
		cmds.add(jarFile);
		
    	File sourceFileDir = simCoder.lspDocument.sourceFileDir;
    	String RUNTIME_USER_DIR = sourceFileDir.toString();

		Util.println("SimulaCoder.doRunGeneratedJar: RUNTIME_USER_DIR: " + RUNTIME_USER_DIR);
		if (RUNTIME_USER_DIR.length() > 0) {
			cmds.add("-userDir");
			cmds.add(RUNTIME_USER_DIR);
		}
		
		addRTArguments(cmds);
		
		if(LspDocument.noPopup)			cmds.add("-noPopup");			
//		if (Option.rts.SOURCE_FILE != null)	cmds.add(Option.rts.SOURCE_FILE);
		
		Thread vt = Thread.startVirtualThread(() -> {
			doExecuteJarFile(simCoder, jarFile, cmds);
		});
		
		// Optional: wait for the virtual thread to finish
		if(join) {
			try { vt.join(); } catch (InterruptedException e) {}
		}
		
//		if (Option.internal.DEBUGGING)
//			Util.println("------------  CLEANING UP TEMP FILES  ------------");
//		LspDocument.deleteTempFiles(simCoder.simulaTempDir);
	}

	/// Execute JarFile.
	/// @param jarFile a jarFile
	/// @param arg the arguments
	/// @throws IOException if something went wrong.
	private static void doExecuteJarFile(final SimulaCoder simCoder, final String jarFile, final Vector<String> arg) {
		ProgramModule programModule = simCoder.lspDocument.currentSimBuilder.syntaxTree;
		if (!programModule.isExecutable()) {
			if (Option.verbose)
				Util.println("Separate Compilation - No Execution of .jar File: " + jarFile);
		} else if (LspDocument.noExecution) {
			if (Option.verbose)
				Util.println("Option 'noexec' ==> No Execution of .jar File: " + jarFile);
		} else {
			if (Option.verbose) {
				Util.println("------------  EXECUTION SUMMARY  ------------");
				Util.println("Execute .jar File");
			}
			int exitValue3 = Util.execute(arg);
			if (Option.verbose)
				Util.println("END Execute .jar File. Exit value=" + exitValue3);
			if(exitValue3 != 0) {
				Util.println("SimulaCompiler.doCompile: Exit value = " + exitValue3);
		    	Util.doListDirectory("SimulaCompiler.doExecuteJarFile: ", ""+simCoder.tempClassFileDir);
		    	Util.doListDirectory("SimulaCompiler.doExecuteJarFile: ", ""+simCoder.tempClassFileDir + "/" + LspDocument.packetName);
		    	JarFileBuilder.listJarFile("SimulaCompiler.doExecuteJarFile: ",new File(jarFile));
				throw new RuntimeException("Execution of "+jarFile+" failed. ExitValue = "+exitValue3);
			}
		}
	}

	// ============================== Simula Testbatch Utilities =============================

	
	/// Simula Testbatch Utility.
	/// 
	/// Called from SimulaLanguageServer.main when option: --debugRun
	/// Otherwise: Not used
	public static void doOpen(URI documentUri) {
		// Remove time, date, and headers from Logger output.
		System.setProperty("java.util.logging.SimpleFormatter.format", "%4$s: %5$s%n");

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
			Util.println("SimulaExecutor.doOpen: documentUri: " + documentUri);
			String content = Files.readString(Path.of(documentUri));
			SimulaTextDocumentService simulaTextDocumentService = LspGlobal.getSimulaTextDocumentService();
			TextDocumentItem textDocument = new TextDocumentItem(documentUri.toString(), "Simula", version, content);

			DidOpenTextDocumentParams params = new DidOpenTextDocumentParams();
			params.setTextDocument(textDocument);
//			IO.println("SourceModule.doOpenSimulaModule: " + params);
			simulaTextDocumentService.didOpen(params);
		} catch (IOException e) {
			e.printStackTrace();
		}

	}

	/// Simula Testbatch Utility.
	/// 
	/// Generate code and execute simula program
	/// Called from:
	/// 	SimulaTestBatch'TestBatchLauncher
	/// 	SimulaLanguageServer.main  when --debugRun
//	public static void doBuildAndCodeAndRun(final URI documentUri, List<String> argv) {
	public static void doCodeAndRun(final URI documentUri, List<String> argv) {
		Util.println("SimulaExecutor.doCodeAndGenerateJarfile: documentUri: " + documentUri);
		Util.println("SimulaExecutor.doCodeAndGenerateJarfile: LspDocument.simulaRtsLib: " + LspDocument.simulaRtsLib);
    	
    	if(argv != null) {
	    	String[] args = argv.toArray(new String[0]);
			Option.decodeArguments(args);
    	}
    	LspDocument lspDocument = DocumentSet.getDocument(documentUri);
    	if(Option.TESTING_BUILDING) {
	    	if(lspDocument.currentSimBuilder.nErrors != 0)
	    		Util.IERR("Can't generate code due to " + lspDocument.currentSimBuilder.nErrors + " errors.");
    	} else {
	    	SimulaBuilder simBuilder = lspDocument.doSemanticTokensFull();
			Util.println("SimulaExecutor.doCodeAndGenerateJarfile: simBuilder DONE: nErrors=" + simBuilder.nErrors);
	    	if(simBuilder.nErrors != 0)
	    		Util.IERR("Can't generate code due to " + simBuilder.nErrors + " errors.");
    	}
    	
    	SimulaCoder simCoder = lspDocument.doCoding();
		Util.println("SimulaExecutor.doCodeAndGenerateJarfile: simCoder DONE: nErrors=" + simCoder.nErrors);
    	if(simCoder.nErrors != 0)
    		Util.IERR("Can't run due to " + simCoder.nErrors + " errors.");
    	
    	SimulaExecutor.doRunGenerateJarfile(lspDocument, argv, true);
	}


	/// Simula Testbatch Utility.
	/// 
	/// Called from SimulaLanguageServer.main when option: --debugRun
	/// Otherwise: Not used
	public static void doClose(URI documentUri) {
		SimulaTextDocumentService simulaTextDocumentService = LspGlobal.getSimulaTextDocumentService();
		TextDocumentIdentifier textDocument = new TextDocumentIdentifier(documentUri.toString());
		DidCloseTextDocumentParams params = new DidCloseTextDocumentParams(textDocument);		
		simulaTextDocumentService.didClose(params);
	}

}
