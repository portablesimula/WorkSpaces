package simula.lsp;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Vector;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.PublishDiagnosticsParams;
import org.eclipse.lsp4j.TextDocumentContentChangeEvent;

import simula.lsp.builder.DocumentTextUpdater;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.builder.SourceTextReader;
import simula.lsp.builder.token.LexToken;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.declaration.StandardClass;
import simula.lsp.syntaxClass.statement.ProgramModule;
import simula.lsp.utilities.Comn;
import simula.lsp.utilities.LOG;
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
	final public File sourceFileDir;
	public int documentVersion;
	
	public String sourceCode;
	public List<String> sourceLines;
	
	public SimulaBuilder currentSimBuilder;
//	public SimulaCoder simCoder;
	public SimulaCoder currentSimCoder;
	

	/// The Compiler mode.
//	public CompilerMode compilerMode;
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
    	    	
    	Path documentPath = this.getDocumentPath();
    	File documentFile = this.getDocumentFile();
    	File parentFile = documentFile.getParentFile();
//    	Option.rts.RUNTIME_USER_DIR = parentFile.toString();
    	
    	if(Option.verbose) {
	    	Util.println("NEW LspDocument: documentUri: " + documentUri);
	    	Util.println("NEW LspDocument: documentPath: " + documentPath);
	    	Util.println("NEW LspDocument: documentFile: " + documentFile);
	    	Util.println("NEW LspDocument: parentFile: " + parentFile);
    	}
            	
    	this.sourceFileDir = parentFile;
    	this.documentVersion = documentVersion;
    	this.sourceCode = sourceCode;    		    		
    	sourceFileName = documentFile.toString();
		sourceName = getSourceName(documentPath.toString());
		externalJarFileNames = new Vector<String>();
		compileViaJavaSource = false;
		StandardClass.INITIATE(this);
		createJarFilesDirectory();
    	
    	// Expand SourceCode
		this.sourceLines = getLines(sourceCode);
        // Add extra EOF-Mark
		this.sourceLines.add(""+(char)SourceTextReader.EOF_MARK);

    	if(Option.verbose) Util.println("NEW LspDocument: DONE");
    }
    
    public Path getDocumentPath() {
//    	return Paths.get(documentUri.getPath());
    	return Path.of(documentUri);
    }
    
    public File getDocumentFile() {
    	return new File(documentUri);
    }
    
    public static List<String> getLines(String text){
    	List<String> lines; // = new ArrayList<String>();
    	// Split source text into lines keeping newline characters
        String[] linesArray = text.split("(?<=\\n)");
        lines = new ArrayList<>(Arrays.asList(linesArray));
		if(Option.verbose) {
			Util.println("\nLspDocument.getLines: INPUT Text|" + Comn.printable(text) + '|');
			int i = 0;
			for(String line:lines) {
				Util.println("LspDocument.getLines: line " + (i++) + "|" + Comn.printable(line) + '|');			
			}
		}
    	return lines;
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

	public SimulaBuilder doSemanticTokensFull() {
		Util.println("LspDocument.doSemanticTokensFull: documentUri: " + this.getUri());
		@SuppressWarnings("unused")
		List<Integer> semtokens = LspDocument.semanticTokensFull(this.getUri());
		
    	SimulaBuilder simBuilder = this.currentSimBuilder;
    	return simBuilder;
	}

	public SimulaCoder doCoding() {
    	SimulaCoder simCoder = null;
    	try {
			simCoder = new SimulaCoder(this);
			simCoder.doCodeGeneration(this.getSyntaxTree());
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
    	return simCoder;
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

//	/// Set the text document's SyntaxTree.
//	public void setSyntaxTree(final ProgramModule syntaxTree) {
//		this.syntaxTree = syntaxTree;
//	}

	/// Get the text document's diagnostics.
	public List<Diagnostic> getDiagnostis() {
		return currentSimBuilder.diagnostics;
	}
	
//	public void addDiagnostic(Diagnostic diagnostic) {
//		simBuilder.diagnostics.add(diagnostic);
//	}

//	/// Set the text document's diagnostics.
//	public void setDiagnostics(final List<Diagnostic> diagnostics) {
//		this.diagnostics = diagnostics;
//	}

	/// Get the text document's uri.
	public URI getUri() {
		return documentUri;
	}

//	/// Set the text document's uri.
//	public void setUri(final String uri) {
//		documentUri = uri;
//	}

	/// Get the version number of this document (it will strictly increase after each change, including undo/redo).
	public int getVersion() {
		return documentVersion;
	}

	/// Set the version number of this document (it will strictly increase after each change, including undo/redo).
	public void setVersion(final int documentVersion) {
		this.documentVersion = documentVersion;
	}

	/// Get the content of the opened text document.
	public String getText() {
//		Util.IERR("LspDocument.getText: NOT IMPL");
		for(String line:sourceLines) {
			LOG.trace("LspDocument.getText: Line|" + Comn.printable(line) + '|');
		}
//		String sourceCode = String.join(System.lineSeparator(), sourceLines);
		String sourceCode = String.join("", sourceLines);
		return sourceCode;
	}

	/// Set the content of the opened text document.
	public void setText(final String text) {
//		Util.IERR("LspDocument.setText: NOT IMPL");
		sourceLines = text.lines()
                .map(String::strip)
                .toList();
		for(String line:sourceLines) {
			LOG.trace("LspDocument.setText: Line|" + Comn.printable(line) + '|');
		}
	}

	
	///The document will save notification is sent from the client to the server before the document is actually saved.
//	public static void willSave(WillSaveTextDocumentParams params, SimulaLanguageServer server) {
	public static void willSave(final URI documentUri, final String reason) {
//    	LspDocument lspDocument = openDocuments.get(documentUri);

		// 2. Add your pre-save routine here
		LOG.trace("Document is about to save: " + documentUri + " due to reason: " + reason);

		// Since TextDocumentSyncKind is 'Full', you already have the latest text state 
		// synchronized via your prior 'didChange' notification handlers.
		performPreSaveCleanup(documentUri);
	}

	private static void performPreSaveCleanup(URI documentUri) {
		// Implement server-side logic here (e.g., locking states, clearing stale caches)
	}
	
	/// Verify that the file referenced by the URI has the same content as the local cash of sourceLines.
	/// @param documentUri URI of file maintained by the Client
	/// @param sourceLines Source lines maintained by this Server
	/// @throws IOException 
	public static void verifyFileContent(final URI documentUri, List<String> sourceLines) throws IOException {
		Path path = Path.of(documentUri);
		String fileText = Files.readString(path);
		List<String> fileLines = getLines(fileText);
        // Add extra EOF-Mark
		fileLines.add(""+(char)SourceTextReader.EOF_MARK);
		int lng1 = fileLines.size();
		int lng2 = sourceLines.size();
		if(lng1 != lng2) {
			Util.printError("LspDocument.verifyFileContent: VERIFIER FAILED: Internal text(size:"+lng2+") differ from saved text(size:"+lng1+"): different size");
			LOG.trace("\nLspDocument.verifyFileContent: INTERNAL Text: ");
			int i = 0;
			for(String line:sourceLines) {
		    	LOG.trace("LspDocument.didSave: line " + (i++) + "|" + Comn.printable(line) + '|');			
			}
			LOG.trace("\nLspDocument.verifyFileContent: FILE Text: ");
			i = 0;
			for(String line:fileLines) {
		    	LOG.trace("LspDocument.verifyFileContent: line " + (i++) + "|" + Comn.printable(line) + '|');			
			}

		}
		int lng = Math.min(lng1, lng2);
		for(int i = 0; i<lng; i++) {
			String fileLine = fileLines.get(i);
			String SourceLine = sourceLines.get(i);
			if(! SourceLine.equals(fileLine)) {
				int lineNumber = i + 1;
				Util.printError("TokenManager.tokenListVerifyer: VERIFIER FAILED: Internal text differ from saved text on line " + lineNumber);
				Util.printError("Saved File: Text(lng:"+fileLine.length()+"): |" + Comn.printable(fileLine) + '|');
				Util.printError("Internal:   Text(lng:"+SourceLine.length()+"): |" + Comn.printable(SourceLine) + '|');
			}
		}
	}

	public void publishDiagnostics() {
		if(! Option.TESTING_BUILDING) Util.IERR("");
		List<Diagnostic> diagnostics = getDiagnostics();
		if(Option.verbose)
			Util.println("LspDocument.publishDiagnostics: " + diagnostics.size());
		PublishDiagnosticsParams params = new PublishDiagnosticsParams(documentUri.toString(), diagnostics);
		SimulaLanguageServer.languageClient.publishDiagnostics(params);
	}

	public void publishDiagnostics(List<Diagnostic> diagnostics) {
		if(Option.TESTING_BUILDING) Util.IERR("");
		PublishDiagnosticsParams params = new PublishDiagnosticsParams(documentUri.toString(), diagnostics);
		SimulaLanguageServer.languageClient.publishDiagnostics(params);
	}

	
	/// The textDocument/semanticTokens/full request is sent from the client
	/// to the server to return the semantic tokens for a whole file.
	public static List<Integer> semanticTokensFull(URI documentUri) {
//		if(TESTING) Util.println("LspDocument.semanticTokensFull: " + documentUri);
    	LspDocument lspDocument = DocumentSet.getDocument(documentUri);
    	if(! Option.TESTING_BUILDING) {
	    	lspDocument.currentSimBuilder = new SimulaBuilder(lspDocument);
	    	lspDocument.currentSimBuilder.doBuilding();
    	}
    	List<Integer> semanticTokens = lspDocument.currentSimBuilder.semTokenList;
    	Util.println("LspDocument.semanticTokensFull: semanticTokens.size=" + semanticTokens.size());
//		TokenManager.validateSemanticTokens(semanticTokens, TokenManager.STANDARD_TOKEN_TYPES.size() - 1);
		return semanticTokens;
	}
	
}
