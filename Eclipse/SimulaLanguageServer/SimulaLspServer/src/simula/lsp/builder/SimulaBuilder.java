package simula.lsp.builder;

import java.io.File;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.lsp4j.Diagnostic;

import simula.lsp.LspDocument;
import simula.lsp.builder.token.LexToken;
import simula.lsp.builder.token.SimpleString;
import simula.lsp.builder.token.TokenManager;
import simula.lsp.syntaxClass.declaration.StandardClass;
import simula.lsp.syntaxClass.statement.ProgramModule;
import simula.lsp.utilities.Comn;
import simula.lsp.utilities.EOTException;
import simula.lsp.utilities.KeyWord;
import simula.lsp.utilities.LOG;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

public class SimulaBuilder {

	final public LspDocument lspDocument;
	
    public SimulaLexer lexer;
//	public List<String> sourceLines;
    
//    public LspDocument simulaCompiler;
    
	/// Compiler state: True while Parsing
	public boolean duringParsing;

	/// Compiler state: True while Checking
	public boolean duringChecking;
	
	
    private LexToken prevParserToken;
    private LexToken currentParserToken;
//	/// The saved Token used by 'saveCurrentToken'
//	private LexToken savedToken;
	/// The rollBackIndex Token used by 'saveCurrentToken', 'rollBackTo' and 'getNextParserToken'
	private int rollBackIndex;

	// Builder generated data structure:
	public ProgramModule syntaxTree; // Root of Syntax Tree
	public int nErrors;
	public List<Diagnostic> diagnostics;
	public List<LexToken> lexTokenList;
	public List<Integer> semTokenList;
	
	public SimulaBuilder(LspDocument lspDocument) {
		this.lspDocument = lspDocument;
    	// INIT:
		this.nErrors = 0;
    	this.diagnostics  = new ArrayList<>();
    	this.lexTokenList = new ArrayList<>();
//    	Util.println("NEW SimulaBuilder: ");

    	lexer = new SimulaLexer(this);

		File desktop = new File(System.getProperty("user.home"), "Desktop");
		if (Option.verbose) {
			// https://docs.oracle.com/javase/tutorial/essential/environment/sysprop.html
			Util.println("------------ NEW SimulaBuilder:  SIMULA ENVIRONMENT SUMMARY  ------------");
			Util.println("Java Home            " + System.getProperty("java.home"));
			Util.println("User Home            " + System.getProperty("user.home"));
			Util.println("Working Directory    " + System.getProperty("user.dir"));
			String s = (desktop.exists()) ? "true " : "false";
			Util.println("Desktop Exists=" + s + " " + desktop.toString());
			Util.println("Java Class Path      " + System.getProperty("java.class.path"));
			Util.println("Java Class Version   " + System.getProperty("java.class.version"));
			Util.println("Java Version         " + System.getProperty("java.version"));
			Util.println("Java VM Spec Version " + System.getProperty("java.vm.specification.version"));
			Util.println("Java Vendor          " + System.getProperty("java.vendor"));
			Util.println("OS name              " + System.getProperty("os.name"));
			Util.println("OS architecture      " + System.getProperty("os.arch"));
			Util.println("OS version           " + System.getProperty("os.version"));
			Util.println("file.encoding        " + System.getProperty("file.encoding"));
			Util.println("defaultCharset       " + Charset.defaultCharset());
//			Util.println("compilerMode         " + args.compilerMode);

			// This will list the current system properties
			// System.getProperties().list(System.out);

			Util.println("------------ NEW SimulaBuilder:  SIMULA VARIABLES SUMMARY  ------------");
			Util.println("LspDocument.sourceFileName     " + lspDocument.documentUri);
			Util.println("LspDocument.sourceFileDir   " + lspDocument.sourceFileDir);
			Util.println("LspDocument.documentVersion " + lspDocument.documentVersion);

			Option.print(" SIMULA VARIABLES SUMMARY");
			
			Util.println("NEW SimulaBuilder: DONE\n\n");
		}
	}
	
	public void doBuilding() {
		if (Option.verbose) Util.println("SimulaBuilder.doBuilding: BEGIN");
		boolean builderTerminateNormally = this.doParsing(this);
		if(Option.TESTING_BUILDING) {
			if(! diagnostics.isEmpty() ) builderTerminateNormally = false;
		}
		List<String> sourceLines = lspDocument.sourceLines;
		
		boolean TESTING = false;//true;
		
		if(TESTING) {
			int lastPrintedLine = 0;
			Util.println("SimulaBuilder.doBuilding: PARSING DONE:");
			Util.println("SimulaBuilder.doBuilding: Line 0: |" + Comn.printable(sourceLines.get(0)) + '|');
			for(LexToken lexToken:lexTokenList) {
				if(lexToken.lineNumber > lastPrintedLine) {
					lastPrintedLine = lexToken.lineNumber;
					Util.println("\nSimulaBuilder.doBuilding: Line " + lastPrintedLine + ": |" + Comn.printable(sourceLines.get(lastPrintedLine)) + '|');
				}
				Util.println("SimulaBuilder.doBuilding: LexToken: " + lexToken);				
			}
		}
		
		if(builderTerminateNormally) {	
			this.doChecking();
//		} else {
//			Util.IERR("");
		}
    	this.semTokenList = TokenManager.generateSemanticTokens(sourceLines, lexTokenList);
		if(Option.LEX_VERIFY) {
			TokenManager.tokenListVerifyer(sourceLines, semTokenList);
		}
		if(Option.verbose)
			Util.println("SimulaBuilder.doBuilding: DONE: nErrors=" + nErrors);

		
		if(! Option.TESTING_BUILDING)
			lspDocument.publishDiagnostics(diagnostics);
	}

	// ***************************************************************
	// *** Scanning and Parsing
	// ***************************************************************
	public boolean doParsing(SimulaBuilder simBuilder) {
		boolean builderTerminateNormally = false;
		lspDocument.currentSimBuilder.duringParsing = true;
    	LOG.trace("SimulaBuilder.doParsing: BEGIN");
    	
        // Do the actual Building
		simBuilder.getNextParserToken();
		simBuilder.syntaxTree = new ProgramModule();
        try {
        	simBuilder.syntaxTree.doBuild(simBuilder);
        	builderTerminateNormally = true;
        } catch(EOTException e) {
			System.err.println("SimulaBuilder: GOT EXCEPTION: " + e.getMessage());
//			e.printStackTrace();
			simBuilder.lexer.flush();
        }

    	LOG.trace("SimulaBuilder: syntaxTree, tokenList and diagnostics DONE");
//    	Util.println("SimulaBuilder: this.syntaxTree: "+simBuilder.syntaxTree); // Root of Syntax Tree
//    	Util.println("SimulaBuilder: this.diagnostics: "+simBuilder.diagnostics);
//    	Util.println("SimulaBuilder: this.tokenList: "+simBuilder.tokenList);
//		
//    	simBuilder.printAll(" AFTER NEW SimulaBuilder: ");
		
    	return builderTerminateNormally;
	}

	// ***************************************************************
	// *** Semantic Checker
	// ***************************************************************
	public void doChecking() {
		if (Option.internal.TRACING)
			Util.println("BEGIN Semantic Checker");
		lspDocument.currentSimBuilder.duringParsing = false;
		lspDocument.currentSimBuilder.duringChecking = true;
    	LOG.trace("SimulaBuilder.doChecking: BEGIN");
		StandardClass.ENVIRONMENT.doChecking();
		ProgramModule programModule = lspDocument.currentSimBuilder.syntaxTree;
		programModule.doChecking();
		
//		programModule.doChecking();
		if (Option.internal.TRACING) {
			Util.println("END Semantic Checker: \"" + programModule + "\"");
			if (Option.internal.TRACE_CHECKER_OUTPUT && programModule != null)
				programModule.print(0);
		}
		if(Option.verbose) Util.println("SimulaBuilder.doChecking: " + lspDocument.currentSimBuilder.lspDocument.sourceName + ": Semantic Checker completed");
		lspDocument.currentSimBuilder.duringChecking = false;
		if(Option.internal.PRINT_SYNTAX_TREE > 0) {
			Util.println("\nSimulaCompiler.doCompile: =========== Resulting Syntax Tree after Checking ================");
			programModule.printTree(1);
		}
		
		if (nErrors > 0) {
			String msg="Compiler terminate " + lspDocument.sourceName + " after " + nErrors + " errors during semantic checking";
//			Thread.dumpStack();
			Util.println(msg);
//			Thread.dumpStack();
//			throw new RuntimeException(msg);
		}
//		this.printSyntaxTree("SimulaBuilder.doChecking: DONE: ");
	}


	public void addError(Diagnostic diagnostic) {
		diagnostics.add(diagnostic);
		nErrors++;
	}

	public void addDiagnostic(Diagnostic diagnostic) {
		diagnostics.add(diagnostic);
	}
	
    public int getSourceLineNumber() {
    	return lexer.getSourceLineNumber();
    }
	
	public void consume(int... keyWords) {
		LexToken lexToken = getCurrentParserToken();
//		Util.println("PsiBuilder.consume: lexToken=" + KeyWord.edit(lexToken.keyWord));
		boolean OK = false;
		LOOP:for(int keyWord:keyWords) {
//			Util.println("PsiBuilder.consume: TEST: " + KeyWord.edit(keyWord) + " == " + KeyWord.edit(lexToken.keyWord));
			if(lexToken.keyWord == keyWord) {
//				Util.println("PsiBuilder.consume: GOT IT: " + KeyWord.edit(keyWord) + " == " + KeyWord.edit(lexToken.keyWord));
				OK = true; break LOOP;
			}
		}
		if(! OK) {
			StringBuilder sb = new StringBuilder();
			boolean first = true;
			for(int keyWord:keyWords) {
				if(! first) sb.append(','); first = false;
				sb.append(KeyWord.edit(keyWord));
			}
			Util.IERR("PsiBuilder.consume("+sb+"): NOT FOUND -- KeyWord " + KeyWord.edit(lexToken.keyWord) + " is not among the expected KeyWords");
		}
//		if(lexToken != getCurrentLexerToken()) Util.STOP();
//		psiTree.addChild(lexToken);
//		lexer.advance();
		getNextParserToken();
	}
	
	public void setParsingBoundPairList(boolean parsingBoundPairList) {
		lexer.setParsingBoundPairList(parsingBoundPairList);
	}

	/// Return previous 'Parser' token.
	/// Skip Comment, Whitespace and Newline tokens.
    public LexToken getPrevParserToken() {
    	return prevParserToken;
    }

	/// Return current 'Parser' token.
	/// Skip Comment, Whitespace and Newline tokens.
    public LexToken getCurrentParserToken() {
    	return currentParserToken;
    }

	/// Save current Token
	public void saveCurrentToken() {
		rollBackIndex = lexTokenList.size() - 1;
		
		currentParserToken = prevParserToken;
		prevParserToken = null;
	}

	public void	rollBackTo(LexToken prev, String debugInfo) {
//		Util.println("PsiBuilder.rollBackTo: "+prev);
//		Util.println("PsiBuilder.rollBackTo: CurrentParserToken: "+getCurrentParserToken());
//		Util.println("PsiBuilder.rollBackTo: =========== tokenList: BAKLENGS");
		int n = lexTokenList.size();
		rollBackIndex = -1;
		LOOP:for(int i=n-1;i>=0;i--) {
//			Util.println("PsiBuilder.rollBackTo: token "+i+": "+tokenList.get(i));	
			if(lexTokenList.get(i) == prev) {
//				Util.println("PsiBuilder.rollBackTo: FOUND: " + i + ": " + prev);	
				rollBackIndex = i + 1;
				break LOOP;
			}
		}
		if(rollBackIndex < 0) Util.IERR("");
		currentParserToken = prev;
//		Util.println("PsiBuilder.rollBackTo: END rollBackIndex="+rollBackIndex);
	}

	/// Return next 'Parser' token.
	/// Skip Comment, Whitespace and Newline tokens.
	public LexToken getNextParserToken() {
		prevParserToken = currentParserToken;
		if(rollBackIndex > 0) {
			do { currentParserToken = lexTokenList.get(rollBackIndex++);
			} while(! currentParserToken.isParserToken());
			if(rollBackIndex >= lexTokenList.size()) rollBackIndex = 0;
//			Util.println("PsiBuilder.getNextParserToken: currentParserToken="+currentParserToken);
    	} else currentParserToken = lexer.getNextParserToken(); // And then advance the lexer.	
    	return currentParserToken;
	}

	public boolean eof() {
		return lexer.eof();
	}
    
    /// Get text string, possibly concatenated.
    /// 
    /// string = simple-string { string-separator simple-string }
    /// 
    ///    string-separator = token-separator { token-separator }
    /// 
    /// @param prevToken first SimpleSring
    /// @return resulting String
    /// 
    public String getTextString(LexToken prevToken) {
//		Util.IERR("SJEKK DETTE");
//		LexToken nextToken = prevToken;
//		Util.println("\n\nSimulaBuilder.getTextString: nextToken: "+nextToken);
		String result = ((SimpleString)prevToken).value;
    	while(getCurrentParserToken() instanceof SimpleString str) {
    		result += str.value;
//    		Util.println("SimulaBuilder.getTextString: RESULT: "+result);
//        	Util.println("SimulaBuilder.getTextString: NEXT TOKEN: "+nextToken);
//    		Util.IERR("SJEKK DETTE");
        	getNextParserToken();
    	}
//    	Util.println("SimulaBuilder.getTextString: RETURN TEXT: ]"+result+"[\n\n");
    	return result;
    }
    
	public void printAll(String title) {
    	Util.println("\n");
//    	dumpSyntaxTree();
		printSyntaxTree(title);
		printDiagnostics(title);
		printTokenList(title);
//		Util.STOP();
	}
	
//	private void dumpSyntaxTree() {
//		Util.println("SimulaBuilder.dumpSyntaxTree: ProgramModule: " + syntaxTree);
//		DeclarationScope mainModule = syntaxTree.mainModule;
//		Util.println("SimulaBuilder.dumpSyntaxTree: ProgramModule.mainModule: " + mainModule.getClass().getSimpleName() + " " + mainModule);
//		if(mainModule instanceof MaybeBlockDeclaration blk) {
//			Util.println("SimulaBuilder.dumpSyntaxTree: Block: " + ObjectKind.edit(blk.declarationKind));
////			blk.print(4);
//			blk.printTree(4);
//		}
//		Util.STOP();
//	}
	
	public void printSyntaxTree(String title) {
		Option.internal.PRINT_SYNTAX_TREE = 3;
		Util.println("======================================== BEGIN SYNTAX TREE: " + title + " ============================ ");
		Util.println("SSimulaBuilder.printSyntaxTree: syntaxTree: " + syntaxTree.getClass().getSimpleName() + "  " + syntaxTree.getIdentifier());
		Util.println("SSimulaBuilder.printSyntaxTree: syntaxTree: " + syntaxTree.mainModule.getClass().getSimpleName() + "  " + syntaxTree.mainModule.identifierValue());
//		if(syntaxTree.mainModule != null) syntaxTree.print(0);
		if(syntaxTree.mainModule != null) syntaxTree.printTree(0);
		Util.println("======================================== ENDOF SYNTAX TREE: " + title + " ============================ ");
	}

	public void printDiagnostics(String title) {
		LOG.trace("++++++++++++++++ BEGIN DIAGNOSTICS: " + title + " ++++++++++++++++++");
		for(Diagnostic diagnostic:diagnostics) LOG.trace(Util.edDiagnostic(diagnostic));			
		LOG.trace("++++++++++++++++ ENDOF DIAGNOSTICS: " + title + " ++++++++++++++++++");
	}
	
	public void printTokenList(String title) {
		Util.println("======================================== BEGIN TOKEN LIST: " + title + " ============================ ");
		for(LexToken lexToken:lexTokenList) {
			Util.println(""+lexToken);
		}
		Util.println("======================================== ENDOF TOKEN LIST: " + title + " ============================ ");		
	}

	
}
