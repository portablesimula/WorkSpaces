package simula.lsp.exec;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Vector;

import com.google.gson.JsonPrimitive;

import simula.lsp.DocumentManager;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.coder.JarFileBuilder;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.statement.ProgramModule;
import simula.lsp.utilities.LOG;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

public class SimulaExecutor {

	// ***************************************************************
	// *** Static variables used during Run Generated Jar
	// ***************************************************************
	public static boolean RTOption_VERBOSE;
	public static boolean RTOption_BLOCK_TRACING;
	public static boolean RTOption_GOTO_TRACING;
	public static boolean RTOption_QPS_TRACING;
	public static boolean RTOption_SML_TRACING;


    /// Add Runtime options to the argument vector.
    /// @param args the argument vector
	public static void addRTArguments(Vector<String> args) {
		if(SimulaExecutor.RTOption_VERBOSE) args.add("-verbose");
		if(SimulaExecutor.RTOption_BLOCK_TRACING) args.add("-blockTracing");
		if(SimulaExecutor.RTOption_GOTO_TRACING) args.add("-gotoTracing");
		if(SimulaExecutor.RTOption_QPS_TRACING) args.add("-qpsTracing");
		if(SimulaExecutor.RTOption_SML_TRACING) args.add("-smlTracing");
//		if(SimulaExecutor.RTOption_USER_DIR != null) {
//			args.add("-userDir");
//			args.add(SimulaExecutor.RTOption_USER_DIR);
//		}
	}

	// ***************************************************************
	// *** Run generated .jar File
	// ***************************************************************

	/// Called from:
	/// - SimulaWorkspaceService.doRun
	/// - SimulaExecutor.doCodeAndGenerateJarfile
//	public static void doRunGenerateJarfile(final DocumentManager documentManager, final List<Object> args, final boolean join) {
	public static void doRunGenerateJarfile(final DocumentManager documentManager, final List<?> args, final boolean join) {
    	ProgramModule programModule = documentManager.getSyntaxTree();
		Util.println("SimulaExecutor.doCodeAndGenerateJarfile: programModule: " + programModule);
    	
//		for(Object arg:args) {
		for(int i=0;i<args.size();i++) {
//			String key = ((JsonPrimitive) args.get(i)).getAsString();
			String arg = args.get(i).toString();
			Util.println("SimulaExecutor.doCodeAndGenerateJarfile: arg: " + arg.getClass().getSimpleName() + "  " + arg);
			
		}
		
    	if(programModule.isExecutable()) {
    		SimulaExecutor.doRunGeneratedJar(documentManager.currentSimCoder, join);
    	}
	}

	/// Called from RunDebugManager.launch.
	public static void doRunGenerateJarfile(final DocumentManager documentManager, final Map<String, Object> launchArgs, final boolean join) {
        Boolean stopOnEntry = (Boolean) launchArgs.getOrDefault("stopOnEntry", false);
        File sourceFileDir = documentManager.sourceFileDir;
        SimulaCoder.RTOption_USER_DIR = sourceFileDir.getAbsolutePath();
        launchArgs.forEach((key, value) -> {
        	System.out.println(key + ": " + value);
            LOG.info("SimulaExecutor.doRunGenerateJarfile: " + key + ": " + value);
            switch(key) {
	            case "verbose":      SimulaExecutor.RTOption_VERBOSE = true; break;
	            case "blockTracing": SimulaExecutor.RTOption_BLOCK_TRACING = true; break;
	            case "gotoTracing":  SimulaExecutor.RTOption_GOTO_TRACING = true; break;
	            case "qpsTracing":   SimulaExecutor.RTOption_QPS_TRACING = true; break;
	            case "smlTracing":   SimulaExecutor.RTOption_SML_TRACING = true; break;
            }
        });
		
        LOG.info("SimulaExecutor.doRunGenerateJarfile: DETTE MÅ FORSTÅS OG IMPLEMENTERES");
        LOG.info("SimulaExecutor.doRunGenerateJarfile: documentUri:   " + documentManager.getUri());
        LOG.info("SimulaExecutor.doRunGenerateJarfile: stopOnEntry:   " + stopOnEntry);
        LOG.info("SimulaExecutor.doRunGenerateJarfile: sourceFileDir: " + sourceFileDir);

		ProgramModule programModule = documentManager.getSyntaxTree();
		Util.println("RunDebugManager.doCodeAndGenerateJarfile: programModule: " + programModule);
    	
    	if(programModule.isExecutable()) {
    		SimulaExecutor.doRunGeneratedJar(documentManager.currentSimCoder, join);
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
		Util.println("SimulaCoder.doRunGeneratedJar: Option.rts.RUNTIME_USER_DIR: " + Option.rts.RUNTIME_USER_DIR);
		if (Option.rts.RUNTIME_USER_DIR.length() > 0) {
			cmds.add("-userDir");
			cmds.add(Option.rts.RUNTIME_USER_DIR);
		}
		
		addRTArguments(cmds);
		
		if(DocumentManager.noPopup)			cmds.add("-noPopup");			
		if (Option.rts.SOURCE_FILE != null)	cmds.add(Option.rts.SOURCE_FILE);
		
		Thread vt = Thread.startVirtualThread(() -> {
			doExecuteJarFile(simCoder, jarFile, cmds);
		});
		
		// Optional: wait for the virtual thread to finish
		if(join) {
			try { vt.join(); } catch (InterruptedException e) {}
		}
		
//		if (Option.internal.DEBUGGING)
//			Util.println("------------  CLEANING UP TEMP FILES  ------------");
//		DocumentManager.deleteTempFiles(simCoder.simulaTempDir);
	}

	/// Execute JarFile.
	/// @param jarFile a jarFile
	/// @param arg the arguments
	/// @throws IOException if something went wrong.
	private static void doExecuteJarFile(final SimulaCoder simCoder, final String jarFile, final Vector<String> arg) {
		ProgramModule programModule = simCoder.documentManager.currentSimBuilder.syntaxTree;
		if (!programModule.isExecutable()) {
			if (Option.verbose)
				Util.println("Separate Compilation - No Execution of .jar File: " + jarFile);
		} else if (DocumentManager.noExecution) {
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
		    	Util.doListDirectory("SimulaCompiler.doExecuteJarFile: ", ""+simCoder.tempClassFileDir + "/" + DocumentManager.packetName);
		    	JarFileBuilder.listJarFile("SimulaCompiler.doExecuteJarFile: ",new File(jarFile));
				throw new RuntimeException("Execution of "+jarFile+" failed. ExitValue = "+exitValue3);
			}
		}
	}

	
	/// Testing Utility.
	/// 
	/// Generate code and execute simula program
	/// Called from:
	/// 	SimulaTestBatch'TestBatchLauncher
	/// 	SimulaLanguageServer.main  when --debugRun
	public static void doBuildAndCodeAndRun(final URI documentUri, List<String> argv) {
//		Util.println("SimulaExecutor.doCodeAndGenerateJarfile: documentUri: " + documentUri);
//		Util.println("SimulaExecutor.doCodeAndGenerateJarfile: DocumentManager.simulaRtsLib: " + DocumentManager.simulaRtsLib);
    	if(argv != null) {
	    	String[] args = argv.toArray(new String[0]);
			Option.decodeArguments(args);
    	}
    	DocumentManager documentManager = DocumentManager.getDocumentManager(documentUri);
    	SimulaBuilder simBuilder = documentManager.doBuilding();
		Util.println("SimulaExecutor.doCodeAndGenerateJarfile: simBuilder DONE: nErrors=" + simBuilder.nErrors);
    	if(simBuilder.nErrors != 0)
    		Util.IERR("Can't generate code due to " + simBuilder.nErrors + " errors.");
    	
    	SimulaCoder simCoder = documentManager.doCoding();
		Util.println("SimulaExecutor.doCodeAndGenerateJarfile: simCoder DONE: nErrors=" + simCoder.nErrors);
    	if(simCoder.nErrors != 0)
    		Util.IERR("Can't run due to " + simCoder.nErrors + " errors.");
    	
    	SimulaExecutor.doRunGenerateJarfile(documentManager, argv, true);
	}

}
