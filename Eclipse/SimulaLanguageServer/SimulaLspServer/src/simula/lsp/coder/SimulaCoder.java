package simula.lsp.coder;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Vector;

import org.eclipse.lsp4j.Diagnostic;

import simula.lsp.DocumentManager;
import simula.lsp.builder.JavaSourceFileCoder;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.syntaxClass.statement.ProgramModule;
import simula.lsp.utilities.LOG;
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.ObjectKind;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

public class SimulaCoder {

	final public DocumentManager documentManager;

	// ***************************************************************
	// *** Static variables used during Code Generation
	// ***************************************************************

	/// The .jar File Builder
	public JarFileBuilder jarFileBuilder;

	public File generatedJarFile;

	/// Compiler state: True while generating STM code
	public boolean duringSTM_Coding;

	/// The Simula temp directory
	public File simulaTempDir;
	
	/// Temp directory for generated .java files
	public File tempJavaFileDir;
	
	/// Temp directory for generated .class files
	public File tempClassFileDir;
	
	/// The set of Java SourceFile Coders.
	public Vector<JavaSourceFileCoder> javaSourceFileCoders;

	public int nErrors;
	public List<Diagnostic> diagnostics;

	// ***************************************************************
	// *** Static variables used during Code Generation
	// ***************************************************************

	public static boolean RTOption_VERBOSE;
	public static boolean RTOption_BLOCK_TRACING;
	public static boolean RTOption_GOTO_TRACING;
	public static boolean RTOption_QPS_TRACING;
	public static boolean RTOption_SML_TRACING;
	public static String RTOption_USER_DIR;

	public SimulaCoder(DocumentManager documentManager) {
		this.documentManager = documentManager;
		documentManager.currentSimCoder = this;
    	// INIT:

		// Get an empty Temp Directory:
		simulaTempDir = LspGlobal.getTempFileDir("simula/");
		deleteTempFiles(simulaTempDir);

		// Create temp .class-Files Directory:
		File tmpClassDir = new File(simulaTempDir, "classes/" + DocumentManager.packetName);
		tmpClassDir.mkdirs();
		tempClassFileDir = tmpClassDir.getParentFile();
		LOG.trace("SimulaCompiler.doCodeGeneration: BEGIN: tempClassFileDir="+tempClassFileDir);

		if(DocumentManager.compileViaJavaSource) {
			this.javaSourceFileCoders = new Vector<JavaSourceFileCoder>();
			// Create Temp .java-Files Directory:
			File javatmp = Option.internal.keepJava;
			if (javatmp == null)
				javatmp = simulaTempDir;
			File tmpJavaDir = new File(javatmp, "src/" + DocumentManager.packetName);
			tmpJavaDir.mkdirs();
			this.tempJavaFileDir = tmpJavaDir;
	    	LOG.trace("SimulaCompiler.doCodeGeneration: BEGIN: tempJavaFileDir="+this.tempJavaFileDir);
		}
	}


	public void addError(Diagnostic diagnostic) {
		diagnostics.add(diagnostic);
		nErrors++;
	}

	public void addDiagnostic(Diagnostic diagnostic) {
		diagnostics.add(diagnostic);
	}

	/// Delete temporary .class files.
	/// @param dir temporary .class directory
	private void deleteTempFiles(final File dir) {
		try {
			File[] elt = dir.listFiles();
			if (elt == null)
				return;
			for (File f : elt) {
				if (Option.internal.DEBUGGING) {
					if (f.isFile())
						Util.println("Delete: " + f);
				}
				if (f.isDirectory())
					deleteTempFiles(f);
				f.delete();
			}
		} catch (Exception e) {
			Util.IERR("SimulaBuilder.deleteFiles FAILED: ", e);
			e.printStackTrace();
		}
	}
	
	// ***************************************************************
	// *** Code Generation
	// ***************************************************************
	public void doCodeGeneration(ProgramModule  programModule) throws IOException {
//		Option.print("SimulaCompiler.doCodeGeneration: ");
		
//		Util.println("SimulaCoder.doCodeGeneration: externalJarFiles: " + DocumentManager.externalJarFileNames);
		for (String jarFileName : documentManager.externalJarFileNames) {
			if (Option.internal.DEBUGGING) {
				File jarFile = new File(jarFileName);
				boolean exist = jarFile.exists();
				boolean cread = jarFile.canRead();
				Util.println("Precompiled Library:      \"" + jarFile + "\", exists=" + exist + ", canRead=" + cread);
				JarFileBuilder.listJarFile("SimulaCoder.doCodeGeneration: ",jarFile);
			}
			JarFileBuilder.writeJarEntriesToTempClassFiles(this, jarFileName);
		}
		
//    	Util.doListDirectory("SimulaCoder.doCodeGeneration: ", ""+SimulaCoder.tempClassFileDir);
//    	Util.doListDirectory("SimulaCoder.doCodeGeneration: ", ""+SimulaCoder.tempClassFileDir + "/" + DocumentManager.packetName);
		
		if ((! DocumentManager.compileViaJavaSource)) {
			if (Option.internal.TRACING) Util.println("BEGIN Generate .class Output Code");
			// *** Generate .class files
			programModule.createJavaClassFile(this);
			if(DocumentManager.verbose) Util.println(documentManager.sourceName + ": Class Files Generated - Directly");
		} else {
			if (Option.internal.TRACING) Util.println("BEGIN Generate .java Output Code");
			// *** Generate .java intermediate code
			programModule.doJavaCoding(this);
			if(DocumentManager.verbose) Util.println("SimulaCompiler.doCompile: " + documentManager.sourceName + ": Java Source Files Generated");
			if (Option.internal.TRACING) {
				Util.println("END Generate .java Output Code");
				for (JavaSourceFileCoder javaClass : this.javaSourceFileCoders)
					Util.println(javaClass.javaOutputFile.toString());
			}
		}
		if (nErrors > 0) {
			String msg="Compiler terminate " + documentManager.sourceName + " after " + nErrors + " errors during code generation";
			Util.println(msg);
			throw new RuntimeException(msg);
		}

		if (DocumentManager.verbose) fileSummary();
		if (Option.internal.DEBUGGING) {
			Util.println("------------  CLASSPATH DETAILS  ------------");
			Util.println("Java PathSeparator " + System.getProperty("path.separator"));
			Util.println("Java ClassPath     " + System.getProperty("java.class.path"));
		}

		if(DocumentManager.compileViaJavaSource) {
			// ***************************************************************
			// *** CALL JAVA COMPILER
			// *** POSSIBLE -- DO BYTE_CODE_ENGINEERING
			// *** POSSIBLE - LIST GENERATED .class FILES
			// ***************************************************************
			JavaCoding.doCallJavaCompiler(this);
			ByteCodeEngineering.doByteCodeEngineering(this);
			if(Option.internal.LIST_GENERATED_CLASS_FILES)
				listGeneratedClassFiles();
		}
		
//		// ***************************************************************
//		// *** CRERATE AND WRITE ATTRIBUTE .jar FILE INLINE
//		// ***************************************************************
		this.generatedJarFile = JarFileBuilder.writeAttributeFile(this, programModule);
		
//		if (DocumentManager.verbose) printSummary(simBuilder);
//		deleteTempFiles(SimulaCoder.tempClassFileDir);
		Util.println("SimulaCoder.doCodeGeneration: FINISHED(2): generatedJarFile="+generatedJarFile);
	}
	
	// ***************************************************************
	// *** Run generated .jar File
	// ***************************************************************
	public void doRunGeneratedJar(final boolean join) {
		Util.println("doRunGeneratedJar: generatedJarFile="+generatedJarFile);
		Util.println("doRunGeneratedJar: generatedJarFile="+generatedJarFile);
		Util.println("doRunGeneratedJar: generatedJarFile="+generatedJarFile);
		Util.println("doRunGeneratedJar: generatedJarFile="+generatedJarFile);
		Vector<String> cmds = new Vector<String>();
		String jarFile = this.generatedJarFile.toString();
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
			doExecuteJarFile(jarFile, cmds);
		});
		
		// Optional: wait for the virtual thread to finish
		if(join) {
			try { vt.join(); } catch (InterruptedException e) {}
		}
		
		if (Option.internal.DEBUGGING)
			Util.println("------------  CLEANING UP TEMP FILES  ------------");
		DocumentManager.deleteTempFiles(this.simulaTempDir);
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
	private void doExecuteJarFile(String jarFile, Vector<String> arg) {// throws IOException {
		ProgramModule programModule = this.documentManager.currentSimBuilder.syntaxTree;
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
		    	Util.doListDirectory("SimulaCompiler.doExecuteJarFile: ", ""+this.tempClassFileDir);
		    	Util.doListDirectory("SimulaCompiler.doExecuteJarFile: ", ""+this.tempClassFileDir + "/" + DocumentManager.packetName);
		    	JarFileBuilder.listJarFile("SimulaCompiler.doExecuteJarFile: ",new File(jarFile));
				throw new RuntimeException("Execution of "+jarFile+" failed. ExitValue = "+exitValue3);
			}
		}
	}

	/// Debug utility: listGeneratedClassFiles.
	private void listGeneratedClassFiles() {
		File classFiles = new File(tempClassFileDir, DocumentManager.packetName);
		for (File classFile : classFiles.listFiles()) {
			if(classFile.getName().endsWith(".class"))
				Util.doListClassFile("" + classFile); // List generated .class file
		}
	}

	/// File Summary
	private void fileSummary() {
		Util.println("------------  CODER FILE SUMMARY  ------------");
		Util.println("Package Name:    \"" + DocumentManager.packetName + "\"");
		Util.println("SourceFile Name: \"" + documentManager.sourceName + "\"");
		Util.println("SourceFile Dir:  \"" + documentManager.sourceFileDir + "\"");
		Util.println("TempDir .java:   \"" + tempJavaFileDir + "\"");
		Util.println("TempDir .class:  \"" + tempClassFileDir + "\"");
		Util.println("SimulaRtsLib:    \"" + DocumentManager.simulaRtsLib + "\"");
		Util.println("JarFileDir:      \"" + documentManager.jarFileDir + "\"");
	}

	// ***************************************************************
	// *** PRINT SUMMARY
	// ***************************************************************
	/// Print summary at program end.
	private void printSummary(final SimulaBuilder simBuilder) {
		ProgramModule programModule = simBuilder.syntaxTree;
		File outputJarFile = jarFileBuilder.outputJarFile;
		Util.println("------------  COMPILATION SUMMARY  ------------");
		Util.println("compileViaJavaSource:   \"" + DocumentManager.compileViaJavaSource + "\"");
		if (!programModule.isExecutable()) {
			Util.println("Separate Compiled " + ObjectKind.edit(programModule.mainModule.declarationKind)
			                   + " " + programModule  + " is written to: \"" + outputJarFile + "\"");
			Util.println("Rel Attr.File:   \"" + programModule.getRelativeAttributeFileName() + "\"");
		} else {
    		if(outputJarFile != null) {
    			Util.println("Resulting File:  \"" + outputJarFile.getAbsolutePath() + "\"");
    			Util.println("Main Entry:      \"" + jarFileBuilder.mainEntry + "\"");
    		} else {
    			Util.println("No executable jar-file is generated");    			
    		}
		}
	}

}
