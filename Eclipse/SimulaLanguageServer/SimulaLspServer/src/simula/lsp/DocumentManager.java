package simula.lsp;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Vector;
import java.util.concurrent.ConcurrentHashMap;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.PublishDiagnosticsParams;
import org.eclipse.lsp4j.TextDocumentContentChangeEvent;

import com.google.gson.JsonPrimitive;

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
public class DocumentManager {
	
    // Nøkkelen er filens URI (f.eks. file:///path/to/file.txt)
    private static final ConcurrentHashMap<URI, DocumentManager> openDocuments = new ConcurrentHashMap<>();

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
	
	/// Output messages about what the compiler is doing.
	public static boolean verbose = false; 
	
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
    public DocumentManager(URI documentUri, int documentVersion, String sourceCode) {
    	this.documentUri = documentUri;
    	    	
    	Path documentPath = this.getDocumentPath();
    	File documentFile = this.getDocumentFile();
    	File parentFile = documentFile.getParentFile();
    	Option.rts.RUNTIME_USER_DIR = parentFile.toString();
    	
    	Util.println("NEW DocumentManager: documentUri: " + documentUri);
    	Util.println("NEW DocumentManager: documentPath: " + documentPath);
    	Util.println("NEW DocumentManager: documentFile: " + documentFile);
    	Util.println("NEW DocumentManager: parentFile: " + parentFile);
            	
    	this.sourceFileDir = parentFile;
    	this.documentVersion = documentVersion;
    	this.sourceCode = sourceCode;    		    		
    	sourceFileName = documentFile.toString();
		sourceName = getSourceName(documentPath.toString());
		externalJarFileNames = new Vector<String>();
		compileViaJavaSource = false;
		StandardClass.INITIATE(this);
		createJarFilesDirectory();
		
//		Util.println("NEW DocumentManager: INIT DONE");
    	
    	// Expand SourceCode
		this.sourceLines = getLines(sourceCode);
        // Add extra EOF-Mark
		this.sourceLines.add(""+(char)SourceTextReader.EOF_MARK);

//		simBuilder = new SimulaBuilder(this);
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
        // Convert the text to a mutable ArrayList without newline characters
//        lines = text.lines()
//                .collect(Collectors.toCollection(ArrayList::new));
        
    	// Split source text into lines keeping newline characters
//        String[] linesArray = text.split("(?<=\\r?\\n)");
//        String[] linesArray = text.split("(?<=\\n)", -1);
        String[] linesArray = text.split("(?<=\\n)");
        lines = new ArrayList<>(Arrays.asList(linesArray));

//        // Add extra EOF-Mark
//		lines.add(""+(char)SourceTextReader.EOF_MARK);
		
		LOG.trace("\nDocumentManager.getLines: INPUT Text|" + Comn.printable(text) + '|');
		int i = 0;
		for(String line:lines) {
	    	LOG.trace("DocumentManager.getLines: line " + (i++) + "|" + Comn.printable(line) + '|');			
		}
    	return lines;
    }

	private void createJarFilesDirectory() {
    	// Create output .jar-files Directory
//		Util.println("DocumentManager.createJarFilesDirectory: sourceFileDir=" + documentManager.sourceFileDir);
//		Util.println("DocumentManager.createJarFilesDirectory: jarFileDir=" + SimulaCoder.jarFileDir);
    	if(jarFileDir == null) {
//    		File userDir = new File(System.getProperty("user.dir"));
//    		DocumentManager.jarFileDir = new File(userDir,"bin");
    		jarFileDir = new File(sourceFileDir,"jar");
    	}
    	LOG.trace("DocumentManager.createJarFilesDirectory: jarFileDir=" + jarFileDir);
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

    /// Debug Utility
    public static DocumentManager getDocumentManager(URI documentUri)  {
    	DocumentManager res = openDocuments.get(documentUri);
    	if(res == null) {
    		printOpenDocuments();
    		Util.IERR("No such document: " + documentUri);
    	}
    	else LOG.trace("DocumentManager.getDocumentManager: documentUri ==> " + res.getClass());
    	return res;
    }
    
    private static void printOpenDocuments() {
//        private static final ConcurrentHashMap<String, DocumentManager> openDocuments = new ConcurrentHashMap<>();
    	Util.println("=========== Open Documents:");
        for (URI key : openDocuments.keySet()) {
            Util.println(key.toString());
        }
    }

	public SimulaBuilder doBuilding() {
		Util.println("DocumentManager.doBuilding: documentUri: " + this.getUri());
//		Util.println("DocumentManager.doBuilding: DocumentManager.simulaRtsLib: " + this);
		@SuppressWarnings("unused")
		List<Integer> semtokens = DocumentManager.semanticTokensFull(this.getUri());
		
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
//		Util.IERR("DocumentManager.getText: NOT IMPL");
		for(String line:sourceLines) {
			LOG.trace("DocumentManager.getText: Line|" + Comn.printable(line) + '|');
		}
//		String sourceCode = String.join(System.lineSeparator(), sourceLines);
		String sourceCode = String.join("", sourceLines);
		return sourceCode;
	}

	/// Set the content of the opened text document.
	public void setText(final String text) {
//		Util.IERR("DocumentManager.setText: NOT IMPL");
		sourceLines = text.lines()
                .map(String::strip)
                .toList();
		for(String line:sourceLines) {
			LOG.trace("DocumentManager.setText: Line|" + Comn.printable(line) + '|');
		}
	}
    
	/// The document open notification is sent from the client to the server to
	/// signal newly opened text documents. The document's truth is now managed
	/// by the client and the server must not try to read the document's truth
	/// using the document's uri.
//    public static void didOpen(DidOpenTextDocumentParams params, SimulaLanguageServer server) {
    public static void didOpen(final URI documentUri, final int version, final String sourceCode) {
//        public DocumentManager documentManager = DocumentManager.get(documentUri);
//    	LOG.trace("DocumentManager.didOpen: BEGIN");
    	Util.println("DocumentManager.didOpen: BEGIN: " + documentUri);
    	if(openDocuments.get(documentUri) != null) {
    		Util.IERR("DocumentManager.didOpen: DOKUMENTET FINNES FRA FØR: " + documentUri);
    	}
    	DocumentManager documentManager = new DocumentManager(documentUri, version, sourceCode);
    	openDocuments.put(documentUri, documentManager);
//    	LOG.trace("DocumentManager.didOpen: openDocuments: " + openDocuments);
    	Util.println("DocumentManager.didOpen: openDocuments: " + openDocuments);
    	
//    	documentManager.tryCreateBuilder();

//    	LOG.trace("DocumentManager.didOpen: RETURNS");
    	Util.println("DocumentManager.didOpen: RETURNS");
    }
    

    /// The document change notification is sent from the client to the server to
	/// signal changes to a text document.
//	public static void didChange(DidChangeTextDocumentParams params, SimulaLanguageServer server) {
	public static void didChange(final URI documentUri, final List<TextDocumentContentChangeEvent> changes) {
    	LOG.trace("DocumentManager.didChange: BEGIN");
    	DocumentManager documentManager = getDocumentManager(documentUri);
    	documentManager.sourceLines = DocumentTextUpdater.applyChanges(documentManager.sourceLines, changes);
    	
//    	documentManager.tryCreateBuilder();

    	LOG.trace("DocumentManager.didChange: RETURNS");
	}

	
	///The document will save notification is sent from the client to the server before the document is actually saved.
//	public static void willSave(WillSaveTextDocumentParams params, SimulaLanguageServer server) {
	public static void willSave(final URI documentUri, final String reason) {
//    	DocumentManager documentManager = openDocuments.get(documentUri);

		// 2. Add your pre-save routine here
		LOG.trace("Document is about to save: " + documentUri + " due to reason: " + reason);

		// Since TextDocumentSyncKind is 'Full', you already have the latest text state 
		// synchronized via your prior 'didChange' notification handlers.
		performPreSaveCleanup(documentUri);
	}

	private static void performPreSaveCleanup(URI documentUri) {
		// Implement server-side logic here (e.g., locking states, clearing stale caches)
	}

	
	/// The document save notification is sent from the client to the server when
	/// the document is saved in the client.
	/// @throws IOException 
//	public static void didSave(DidSaveTextDocumentParams params, SimulaLanguageServer server) {
	public static void didSave(final URI documentUri) throws IOException {
    	DocumentManager documentManager = getDocumentManager(documentUri);
		List<String> sourceLines =  documentManager.sourceLines;
		if(Option.CHG_VERIFY) {
			Path path = Path.of(documentUri);
			String fileText = Files.readString(path);
			List<String> fileLines = getLines(fileText);
	        // Add extra EOF-Mark
			fileLines.add(""+(char)SourceTextReader.EOF_MARK);
			int lng1 = fileLines.size();
			int lng2 = sourceLines.size();
			if(lng1 != lng2) {
				Util.printError("DocumentManager.didSave: VERIFIER FAILED: Internal text(size:"+lng2+") differ from saved text(size:"+lng1+"): different size");
				LOG.trace("\nDocumentManager.didSave: INTERNAL Text: ");
				int i = 0;
				for(String line:sourceLines) {
			    	LOG.trace("DocumentManager.didSave: line " + (i++) + "|" + Comn.printable(line) + '|');			
				}
				LOG.trace("\nDocumentManager.didSave: FILE Text: ");
				i = 0;
				for(String line:fileLines) {
			    	LOG.trace("DocumentManager.didSave: line " + (i++) + "|" + Comn.printable(line) + '|');			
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
	}
	

	/// The document close notification is sent from the client to the server
	/// when the document got closed in the client. The document's truth now
	/// exists where the document's uri points to (e.g. if the document's uri is
	/// a file uri the truth now exists on disk).
//	public static void didClose(DidCloseTextDocumentParams params, SimulaLanguageServer server) {
	public static void didClose(final URI documentUri) {
		LOG.trace("DocumentManager.didClose: openDocuments: " + openDocuments);
        openDocuments.remove(documentUri);
        LOG.trace("DocumentManager.didClose: " + documentUri);
        LOG.trace("DocumentManager.didClose: openDocuments: " + openDocuments);
	}

	public void publishDiagnostics(List<Diagnostic> diagnostics) {
		PublishDiagnosticsParams params = new PublishDiagnosticsParams(documentUri.toString(), diagnostics);
		SimulaLanguageServer.languageClient.publishDiagnostics(params);
	}

	
//	private final static boolean TESTING = true;
	/// The textDocument/semanticTokens/full request is sent from the client
	/// to the server to return the semantic tokens for a whole file.
	public static List<Integer> semanticTokensFull(URI documentUri) {
//		if(TESTING) Util.println("DocumentManager.semanticTokensFull: " + documentUri);
    	DocumentManager documentManager = getDocumentManager(documentUri);
    	documentManager.currentSimBuilder = new SimulaBuilder(documentManager);
    	documentManager.currentSimBuilder.doBuilding();
    	List<Integer> semanticTokens = documentManager.currentSimBuilder.semTokenList;
//    	LOG.trace("DocumentManager.semanticTokensFull: semanticTokens.size=" + semanticTokens.size());
//		TokenManager.validateSemanticTokens(semanticTokens, TokenManager.STANDARD_TOKEN_TYPES.size() - 1);
		return semanticTokens;
	}


	public static void doCoding(List<Object> args) throws URISyntaxException {
		Util.println("\n\n\nDocumentManager.doCoding: " + args);
		
		URI documentUri = new URI(((JsonPrimitive) args.get(1)).getAsString());
		Util.println("DocumentManager.doCoding: documentUri=" + documentUri);
    	DocumentManager documentManager = getDocumentManager(documentUri);

		// Parse remaining command line arguments.
    	String simulaRtsLib = "UNDEFINED_RTS_LIB";
		for(int i=2;i<args.size();i++) {
			String key = ((JsonPrimitive) args.get(i)).getAsString();
            switch(key) {
	            case "-verbose":      SimulaCoder.RTOption_VERBOSE = true; break;
	            case "-blockTracing": SimulaCoder.RTOption_BLOCK_TRACING = true; break;
	            case "-gotoTracing":  SimulaCoder.RTOption_GOTO_TRACING = true; break;
	            case "-qpsTracing":   SimulaCoder.RTOption_QPS_TRACING = true; break;
	            case "-smlTracing":   SimulaCoder.RTOption_SML_TRACING = true; break;
	            case "-simulaRtsLib": simulaRtsLib = ((JsonPrimitive) args.get(++i)).getAsString(); break;
            }
		}
        
        File sourceFileDir = documentManager.sourceFileDir;
        SimulaCoder.RTOption_USER_DIR = sourceFileDir.getAbsolutePath();
        
        LOG.info("DocumentManager.doCoding: DETTE MÅ FORSTÅS OG IMPLEMENTERES");
//        LOG.info("DocumentManager.doCoding: programPath: " + programPath);
        LOG.info("DocumentManager.doCoding: documentUri:   " + documentUri);
        LOG.info("DocumentManager.doCoding: simulaRtsLib:  " + simulaRtsLib);
        LOG.info("DocumentManager.doCoding: sourceFileDir: " + sourceFileDir);
        
        DocumentManager.simulaRtsLib = new File(simulaRtsLib);
        LOG.info("DocumentManager.doCoding: DocumentManager.simulaRtsLib: " + DocumentManager.simulaRtsLib);

        documentManager.doCodingAndGenerateJarfile();
	}

	public static void doRun(List<Object> args) throws URISyntaxException {
		Util.println("\n\n\nDocumentManager.doRun: " + args);	
		
//		URI documentUri = new URI( (String) args.get(1));
		URI documentUri = new URI(((JsonPrimitive) args.get(1)).getAsString());
		Util.println("DocumentManager.doRun: documentUri=" + documentUri);
    	DocumentManager documentManager = getDocumentManager(documentUri);
    	documentManager.doRunGenerateJarfile(false);
	}
	
	// Generate code and execute simula program
	// Called from: SimulaLanguageServer.main  when --debugRun
	public static void run(final URI documentUri, List<String> argv) {
//		Util.println("RunDebugManager.run(2): documentUri: " + documentUri);
//		Util.println("RunDebugManager.run(2): DocumentManager.simulaRtsLib: " + DocumentManager.simulaRtsLib);
    	if(argv != null) {
	    	String[] args = argv.toArray(new String[0]);
			Option.decodeArguments(args);
    	}
//    	doRun(documentUri);
    	DocumentManager documentManager = DocumentManager.getDocumentManager(documentUri);
    	documentManager.doCodingAndGenerateJarfile();
    	documentManager.doRunGenerateJarfile(true);
	}

	public void doCodingAndGenerateJarfile() {
    	SimulaBuilder simBuilder = this.doBuilding();
		Util.println("RunDebugManager.doCodeAndGenerateJarfile: simBuilder DONE: nErrors=" + simBuilder.nErrors);
    	if(simBuilder.nErrors != 0)
    		Util.IERR("Can't generate code due to " + simBuilder.nErrors + " errors.");
    	
    	SimulaCoder simCoder = this.doCoding();
		Util.println("RunDebugManager.doCodeAndGenerateJarfile: simCoder DONE: nErrors=" + simCoder.nErrors);
    	if(simCoder.nErrors != 0)
    		Util.IERR("Can't run due to " + simCoder.nErrors + " errors.");
	}

	public void doRunGenerateJarfile(final boolean join) {
    	ProgramModule programModule = this.getSyntaxTree();
		Util.println("RunDebugManager.doCodeAndGenerateJarfile: programModule: " + programModule);
    	
    	if(programModule.isExecutable()) {
    		currentSimCoder.doRunGeneratedJar(join);
    	}
	}

	/// Delete temporary .class files.
	/// @param dir temporary .class directory
	public static void deleteTempFiles(final File dir) {
		if(DocumentManager.verbose) {
			Util.println("SimulaCompiler.deleteTempFiles:  Delete: " + dir);
//			Thread.dumpStack();
		}
        if (! dir.exists()) {
            Util.IERR("File does not exist: " + dir);
            return;
        }
		Path path = dir.toPath();
        try { Files.walk(path)
	             // Sorts in reverse order (subfolders and files first)
	             .sorted(Comparator.reverseOrder())
	             .forEach(p -> {
	                 try {
	             		if(DocumentManager.verbose) {
	             			Util.println("SimulaCompiler.deleteTempFiles: Delete: " + p);
	             		}
	                     Files.delete(p);
	                 } catch (IOException e) {
	                     Util.IERR("Could not delete: " + p + " - " + e.getMessage());
	                 }
	             });
		} catch (Exception e) {
			Util.IERR("SimulaCompiler.deleteFiles FAILED: ", e);
			e.printStackTrace();
		}
    }

}
