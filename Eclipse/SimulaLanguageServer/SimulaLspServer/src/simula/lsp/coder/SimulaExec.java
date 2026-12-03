package simula.lsp.coder;

import java.io.File;
import java.io.IOException;
import java.util.Vector;

import simula.lsp.DocumentManager;
import simula.lsp.syntaxClass.statement.ProgramModule;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

public class SimulaExec {

	// ***************************************************************
	// *** Run generated .jar File
	// ***************************************************************
	public static void doRun(SimulaCoder simCoder) throws IOException {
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
		Util.println("SimulaExec.doRun: Option.rts.RUNTIME_USER_DIR: " + Option.rts.RUNTIME_USER_DIR);
		if (Option.rts.RUNTIME_USER_DIR.length() > 0) {
			cmds.add("-userDir");
			cmds.add(Option.rts.RUNTIME_USER_DIR);
		}
		
		addRTArguments(cmds);
		
		if(DocumentManager.noPopup) {
			cmds.add("-noPopup");			
		}
		if (Option.rts.SOURCE_FILE != null) {
			cmds.add(Option.rts.SOURCE_FILE);
		}
		doExecuteJarFile(simCoder, jarFile, cmds);
		
		if (Option.internal.DEBUGGING)
			Util.println("------------  CLEANING UP TEMP FILES  ------------");
		DocumentManager.deleteTempFiles(simCoder.simulaTempDir);
	}

    /// Add Runtime options to the argument vector.
    /// @param args the argument vector
	public static void addRTArguments(Vector<String> args) {
		if(SimulaCoder.RTOption_VERBOSE) args.add("-verbose");
		if(SimulaCoder.RTOption_BLOCK_TRACING) args.add("-blockTracing");
		if(SimulaCoder.RTOption_GOTO_TRACING) args.add("-gotoTracing");
		if(SimulaCoder.RTOption_QPS_TRACING) args.add("-qpsTracing");
		if(SimulaCoder.RTOption_SML_TRACING) args.add("-smlTracing");
//		if(SimulaCoder.RTOption_USER_DIR != null) {
//			args.add("-userDir");
//			args.add(SimulaCoder.RTOption_USER_DIR);
//		}
	}

	/// Execute JarFile.
	/// @param jarFile a jarFile
	/// @param arg the arguments
	/// @throws IOException if something went wrong.
	private static void doExecuteJarFile(SimulaCoder simCoder, String jarFile, Vector<String> arg) throws IOException {
		ProgramModule programModule = simCoder.documentManager.currentSimBuilder.syntaxTree;
		if (!programModule.isExecutable()) {
			if (DocumentManager.verbose)
				Util.println("Separate Compilation - No Execution of .jar File: " + jarFile);
		} else if (DocumentManager.noExecution) {
			if (DocumentManager.verbose)
				Util.println("Option 'noexec' ==> No Execution of .jar File: " + jarFile);
		} else {
			if (DocumentManager.verbose) {
				Util.println("------------  EXECUTION SUMMARY  ------------");
				Util.println("Execute .jar File");
			}
			int exitValue3 = Util.execute(arg);
			if (DocumentManager.verbose)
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

}
