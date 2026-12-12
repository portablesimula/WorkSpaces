package simula.lsp.coder;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Vector;

import org.eclipse.lsp4j.Diagnostic;

import com.google.gson.JsonPrimitive;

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
	public static String RTOption_USER_DIR;

	public SimulaCoder(DocumentManager documentManager) {
		this.documentManager = documentManager;
		documentManager.currentSimCoder = this;
    	// INIT:

		// Get an empty Temp Directory:
		simulaTempDir = getTempFileDir("simula-");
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

	public void addDiagnostic(Diagnostic diagnostic) {
		diagnostics.add(diagnostic);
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
			if(Option.verbose) Util.println(documentManager.sourceName + ": Class Files Generated - Directly");
		} else {
			if (Option.internal.TRACING) Util.println("BEGIN Generate .java Output Code");
			// *** Generate .java intermediate code
			programModule.doJavaCoding(this);
			if(Option.verbose) Util.println("SimulaCompiler.doCompile: " + documentManager.sourceName + ": Java Source Files Generated");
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

		if (Option.verbose) fileSummary();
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
		
//		if (Option.verbose) printSummary(simBuilder);
//		deleteTempFiles(SimulaCoder.tempClassFileDir);
		
		if (Option.internal.DEBUGGING)
			Util.println("------------  CLEANING UP TEMP FILES  ------------");
        deleteDirectoryRecursively(simulaTempDir.toPath());

		Util.println("SimulaCoder.doCodeGeneration: FINISHED(2): generatedJarFile="+generatedJarFile);
	}
	

	/// Returns an empty temp file directory which is automatically deleted on JVM exit.
	/// @param prefix the wanted directory prefix name
	/// @return an empty temp file directory
	/// @throws IOException 
	private static File getTempFileDir(String prefix) {
        // 1. Create the temporary directory
        Path tempDir;
		try {
			tempDir = Files.createTempDirectory("Simula-");
		} catch (IOException e) {
			Util.IERR("SimulaCoder.getTempFileDir: FAILED");
			return null;
		}
        System.out.println("Created temp dir: " + tempDir);

        // 2. Register a shutdown hook to recursively delete it on JVM exit
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            deleteDirectoryRecursively(tempDir);
			System.out.println("SimulaCoder.getTempFileDir: ShutdownHook: Deleted temp dir: " + tempDir);
        }));
		return (tempDir.toFile());
	}

	
    private static void deleteDirectoryRecursively(Path path) {
        if (Files.notExists(path)) {
//			System.out.println("SimulaCoder.deleteDirectoryRecursively: NOT EXISTS: " + path);
        	return;
        }

        try {
			Files.walkFileTree(path, new SimpleFileVisitor<>() {
			    @Override
			    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
			        Files.delete(file);
			        return FileVisitResult.CONTINUE;
			    }

			    @Override
			    public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
			        Files.delete(dir);
			        return FileVisitResult.CONTINUE;
			    }
			});
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
    }

	public void addError(Diagnostic diagnostic) {
		diagnostics.add(diagnostic);
		nErrors++;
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
