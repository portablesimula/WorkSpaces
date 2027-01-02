package simula.lsp;

import java.io.File;
import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Vector;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.FoldingRange;
import org.eclipse.lsp4j.PublishDiagnosticsParams;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.builder.token.LexToken;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.declaration.StandardClass;
import simula.lsp.syntaxClass.statement.ProgramModule;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

/// Vi må lagre innholdet til dokumentene som er åpne i editoren.
/// Siden editoren kan ha endringer som ikke er lagret til disken ennå,
/// må serveren stole på teksten den får tilsendt over LSP
/// 
/// @author Øystein Myhre Andersen
/// @author Google AI
public class LspDocument {

	final public URI documentUri;
//	public String sourceCode;
//	public List<String> sourceLines;
//	public int documentVersion;
	public DocumentCash documentCash;
	
	final public File sourceFileDir;
		
	public SimulaBuilder currentSimBuilder;
	public SimulaCoder currentSimCoder;
	

	/// The Compiler mode.
	public static boolean compileViaJavaSource;

	/// The source file name.
	public String sourceFileName;

	/// The source file name without .sim
	public String sourceName;
	
	/// The set of external .jar files.
	public Vector<String> externalJarFileNames;

	// Specifies where to place generated executable .jar file;
	// Also used to search for precompiled .jar attribute files
	public File jarFileDir = null;
	
	// Specifies where to search for precompiled classes and procedures
	// If not found, jarFileDir is then searched
	public static File extLib = null;


	// ***************************************************************
	// *** Static variables
	// ***************************************************************

	/// The Simula release identification.
	/// 
	/// NOTE: When updating release id, change version in SimulaExtractor and RuntimeSystem
	public static final String simulaReleaseID = "Simula-2.0";

	/// Packet name used in generated .java files.
	/// NOTE: Must be a single identifier.
	public static String packetName = "simprog";

	/// Where to find the Simula Runtime System.
	public static File simulaRtsLib;
	
	/// Source file is case sensitive.
	public static boolean CaseSensitive=false;
	
//	/// Output messages about what the compiler is doing.
//	public static boolean verbose = false; 
	
	/// Generate warning messages
	public static boolean WARNINGS=true;

	/// TRUE:Do not create popUps at runtime
	public static boolean noPopup = false; 
	
	/// true: Don't execute generated .jar file
	public static boolean noExecution = false;
	
	/// false: Disable all language extensions. In other words,
	/// follow the Simula Standard literally
	public static boolean EXTENSIONS=true;

	
	// ***************************************************************
	// *** Constructor
	// ***************************************************************
    public LspDocument(URI documentUri, int documentVersion, String sourceCode) {
    	this.documentUri = documentUri;
    	File documentFile = new File(getCleanDocumentPath());
    	sourceFileDir = documentFile.getParentFile();
    	sourceFileName = getCleanDocumentPath();
		sourceName = getSourceName(sourceFileName);
		externalJarFileNames = new Vector<String>();
		compileViaJavaSource = false;
		StandardClass.INITIATE(this);
		createJarFilesDirectory();
    	if(Option.verbose) {
	    	Util.println("NEW LspDocument: documentUri:    " + documentUri);
	    	Util.println("NEW LspDocument: sourceFileName: " + sourceFileName);
	    	Util.println("NEW LspDocument: sourceName:     " + sourceName);
	    	Util.println("NEW LspDocument: sourceFileDir:  " + sourceFileDir);
    	}
		this.documentCash = new DocumentCash(documentVersion, sourceCode);
    	if(Option.verbose) Util.println("NEW LspDocument: DONE");
    }
    
    private String getCleanDocumentPath() {
    	String rawPath = documentUri.getRawPath(); 
//    	Util.println("NEW LspDocument: rawPath: " + rawPath);
    	// documentUri: file:///C:/GitHub/WorkSpaces/Eclipse/SimulaLanguageServer/SimulaTestBatch/src/simulaTestBatch/SimulaTest.sim
    	// WINDOWS rawPath:    /C:/GitHub/WorkSpaces/Eclipse/SimulaLanguageServer/SimulaTestBatch/src/simulaTestBatch/SimulaTest.sim
    	String cleanPath = rawPath.startsWith("/") ? rawPath.substring(1) : rawPath;
    	// WINDOWS cleanPath:   C:/GitHub/WorkSpaces/Eclipse/SimulaLanguageServer/SimulaTestBatch/src/simulaTestBatch/SimulaTest.sim
//    	Util.println("NEW LspDocument: cleanPath: " + cleanPath);
    	return cleanPath;
    }

	private void createJarFilesDirectory() {
    	// Create output .jar-files Directory
//		Util.println("LspDocument.createJarFilesDirectory: sourceFileDir=" + lspDocument.sourceFileDir);
//		Util.println("LspDocument.createJarFilesDirectory: jarFileDir=" + SimulaCoder.jarFileDir);
    	if(jarFileDir == null) {
//    		File userDir = new File(System.getProperty("user.dir"));
//    		LspDocument.jarFileDir = new File(userDir,"bin");
    		jarFileDir = new File(sourceFileDir,"jar");
    	}
    	if(Option.verbose) Util.println("LspDocument.createJarFilesDirectory: jarFileDir=" + jarFileDir);
    	jarFileDir.mkdirs();
    	if (! jarFileDir.canWrite()) {
    		Util.IERR("SimulaCompiler.setOutputDir: Unable to write to " + jarFileDir);
    	}    	
    }
    private String getSourceName(String path) {
    	String sourceName = Util.getBaseName(path);
		if (!Util.isJavaIdentifier(sourceName)) {
			String prevName = sourceName;
			sourceName = Util.makeJavaIdentifier(sourceName);
			Util.generalWarning("The source file name '" + prevName + "' is not a legal class identifier. Modified to: " + sourceName);
		}
    	return sourceName;
    }

	/// Get the text document's Token List.
	public List<LexToken> getTokenList() {
		return currentSimBuilder.lexTokenList;
	}

	/// Get the text document's getDiagnostic List.
	public List<Diagnostic> getDiagnostics() {
		return currentSimBuilder.diagnostics;
	}

	/// Get the text document's SyntaxTree.
	public ProgramModule getSyntaxTree() {
		return currentSimBuilder.syntaxTree;
	}

	/// Get the text document's diagnostics.
	public List<Diagnostic> getDiagnostis() {
		return currentSimBuilder.diagnostics;
	}

	/// Get the content of the cashed document.
	public String getDocumentText() {
		return documentCash.getDocumentText();
	}

	/// Set the content of the opened text document.
	public void setDocumentText(final String text) {
		documentCash.setDocumentText(text);	}

	public void publishDiagnostics() {
		List<Diagnostic> diagnostics = getDiagnostics();
		if(Option.verbose)
			Util.println("LspDocument.publishDiagnostics: " + diagnostics.size());
		PublishDiagnosticsParams params = new PublishDiagnosticsParams(documentUri.toString(), diagnostics);
		SimulaLanguageServer.languageClient.publishDiagnostics(params);
	}
	
	public List<FoldingRange> getFoldingRanges() {
		ProgramModule programModule = currentSimBuilder.syntaxTree;
		List<FoldingRange> foldingRanges = programModule.getFoldingRanges();
		Util.println("LspDocument.getFoldingRanges: size=" + foldingRanges.size());
		return foldingRanges;
	}
	
}
