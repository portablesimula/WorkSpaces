/// (CC) This work is licensed under a Creative Commons
/// Attribution 4.0 International License.
/// 
/// You find a copy of the License on the following
/// page: https://creativecommons.org/licenses/by/4.0/
package simula.lsp.syntaxClass.statement;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

import simula.lsp.LspDocument;
import simula.lsp.builder.Parse;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.builder.token.Identifier;
import simula.lsp.builder.token.LexToken;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.SyntaxElement;
import simula.lsp.syntaxClass.Type;
import simula.lsp.syntaxClass.declaration.BlockDeclaration;
import simula.lsp.syntaxClass.declaration.ClassDeclaration;
import simula.lsp.syntaxClass.declaration.ConnectionBlock;
import simula.lsp.syntaxClass.declaration.Declaration;
import simula.lsp.syntaxClass.declaration.DeclarationScope;
import simula.lsp.syntaxClass.declaration.ExternalDeclaration;
import simula.lsp.syntaxClass.declaration.MaybeBlockDeclaration;
import simula.lsp.syntaxClass.declaration.ProcedureDeclaration;
import simula.lsp.syntaxClass.declaration.StandardClass;
import simula.lsp.syntaxClass.declaration.StandardProcedure;
import simula.lsp.syntaxClass.expression.VariableExpression;
import simula.lsp.utilities.Comn;
import simula.lsp.utilities.KeyWord;
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.ObjectKind;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

import org.eclipse.lsp4j.FoldingRange;
import org.eclipse.lsp4j.Position;

/// Simula Program Module.
/// 
/// Link to GitHub: <a href=
/// "https://github.com/portablesimula/WorkSpaces/blob/main/Eclipse/SimulaProjects/Simula/src/simula/compiler/syntaxClass/statement/ProgramModule.java">
/// <b>Source File</b></a>.
/// 
/// <pre>
/// 
/// Simula Standard: Chapter 6 Program Modules
/// 
///	     SIMULA-source-module
///         = [ external-head ] ( program | procedure-declaration | class-declaration )
///
///         external-head = external-declaration ; { external-declaration ; }
///         
///            external-declaration = external-procedure-declaration | external-class-declaration
///            
/// 		program = statement
/// 
/// 		procedure-declaration = [ type ] PROCEDURE procedure-identifier procedure-head procedure-body
/// </pre>
/// 
/// @author SIMULA Standards Group
/// @author Øystein Myhre Andersen
public final class ProgramModule extends Statement {
	
	/// The Variable SYSIN.
	final private VariableExpression sysin;
	
	/// The Variable SYSOUT.
	final private VariableExpression sysout;
	
	/// The mainModule declaration.
	public DeclarationScope mainModule;

	/// The external head
	public Vector<SyntaxElement> externalHead;

	/// Returns the mainModule identifier.
	/// @return the mainModule identifier
	public Identifier getIdentifier() {
		return(mainModule.identifier);
	}

	/// Returns the relative file name.
	/// @return the relative file name
	public String getRelativeAttributeFileName() {
		if(mainModule.declarationKind==ObjectKind.Class) return(LspDocument.packetName+"/CLASS.AF");
		if(mainModule.declarationKind==ObjectKind.Procedure) return(LspDocument.packetName+"/PROCEDURE.AF");
		else return(null);
	}
	  
	/// Returns true if this program mainModule is executable.
	/// @return true if this program mainModule is executable
	public boolean isExecutable() {
		if(mainModule.declarationKind==ObjectKind.SimulaProgram) return(true);
		if(mainModule.declarationKind==ObjectKind.PrefixedBlock) return(true);
		else return(false);
	}

	/// Create a new ProgramModule.
	public ProgramModule() {
		Identifier sysinID = new Identifier("sysin");
		sysin = new  VariableExpression(sysinID);
		sysin.meaning = StandardClass.BASICIO.findMeaning(sysinID);
		sysin.SET_SEMANTICS_CHECKED();
		Identifier sysoutID = new Identifier("sysout");
		sysout = new VariableExpression(sysoutID);
		sysout.meaning = StandardClass.BASICIO.findMeaning(sysoutID);
		sysout.SET_SEMANTICS_CHECKED();
//		Util.println("NEW ProgramModule: sysout.meaning="+sysout.meaning);
	}
	
	public void expectProgramModule(SimulaBuilder simBuilder) {
//		try	{
//			SimulaBuilder simBuilder = this.getSimBuilder();
			if(Option.internal.TRACE_PARSE) Parse.TRACE("Parse Program");
			LspGlobal.setScope(StandardClass.BASICIO);		  // BASICIO Begin
			new ConnectionBlock(sysin, null)            //    Inspect sysin do
			     .setClassDeclaration(StandardClass.Infile);
			new ConnectionBlock(sysout, null)           //    Inspect sysout do
			     .setClassDeclaration(StandardClass.Printfile);
			LspGlobal.getCurrentScope().sourceBlockLevel=0;
			
//			LexToken beginToken = simBuilder.getPrevParserToken();
			LexToken beginToken = simBuilder.getCurrentParserToken();
			Util.println("\nProgramModule.expectProgramModule: BEGIN beginToken=" + beginToken);

			while(Parse.accept(simBuilder, KeyWord.EXTERNAL)) {
//				externalHead = ExternalDeclaration.expectExternalDeclaration(simBuilder, StandardClass.BASICIO);		
				Vector<SyntaxElement> external = ExternalDeclaration.expectExternalDeclaration(simBuilder);	
				if(externalHead == null) externalHead = new Vector<SyntaxElement>();
				externalHead.addAll(external);
				Parse.expect(simBuilder, KeyWord.SEMICOLON);
			}
			
			// Now: Looking for ( program | procedure-declaration | class-declaration )
			
			
			Identifier mayBeClassIdent = Parse.acceptIdentifier(simBuilder);
			if(mayBeClassIdent!=null) {
				if(Parse.accept(simBuilder, KeyWord.CLASS)) {
					mainModule = ClassDeclaration.expectClassDeclaration(simBuilder, mayBeClassIdent);
				}
			    else {
//			    	Util.println("ProgramModule.doBuild: IDENTIFIER ...");
			    	Parse.saveCurrentToken(simBuilder);
			    	mainModule = doParseProgram(simBuilder);
			    }
			}
			else if(Parse.accept(simBuilder, KeyWord.CLASS)) mainModule=ClassDeclaration.expectClassDeclaration(simBuilder, null);
			else {
				Type type=Parse.acceptType(simBuilder);
			    if(Parse.accept(simBuilder, KeyWord.PROCEDURE)) mainModule=ProcedureDeclaration.expectProcedureDeclaration(simBuilder, type);
			    else mainModule = doParseProgram(simBuilder);
			}
			
			StandardClass.BASICIO.declarationList.add(mainModule);
			
//			LexToken endToken = simBuilder.getCurrentParserToken();
			LexToken endToken = simBuilder.getPrevParserToken();
			Util.println("ProgramModule.expectProgramModule: EODOF endToken=" + endToken);
//			this.tokenRange = new LexTokenRange(beginToken, endToken);
			mainModule.tokenRange.setRange(beginToken, endToken);
			this.tokenRange.setRange(beginToken, endToken);

			
			LexToken token = Parse.getCurrentParserToken(simBuilder);
			if(token != null && token.keyWord != KeyWord.EOF) {
				int mrk = simBuilder.lexTokenList.size();
				while(!simBuilder.eof()) simBuilder.getNextParserToken(); // consume tokens  (add it to tokenList)
				int n = simBuilder.lexTokenList.size();
				StringBuilder sb = new StringBuilder();
				for(int i=mrk-1;i<n;i++) {
//					Util.println("NEW ProgramModule: tokenAfter: " + simBuilder.tokenList.get(i));
					sb.append(simBuilder.lexTokenList.get(i).getText());
				}
				String textAfterEnd = Comn.printable(sb.toString());
//				Util.println("NEW ProgramModule: TextAfterEnd: " + Comn.printable(textAfterEnd));
				Position start = simBuilder.lexTokenList.get(mrk-1).getPosition();
				Position end = simBuilder.lexTokenList.get(n-1).getPosition();
				if(! textAfterEnd.equals(";")) Util.warning(simBuilder, start, end, "Text after Program end: \"" + textAfterEnd + '"');
			}
			
			if(Option.verbose) Util.TRACE("ProgramModule: END NEW SimulaProgram: "+toString());
//		} catch(Throwable e) {
//			e.printStackTrace();
//			Util.IERR();
//		}
	}
	
	/// Parse Simula Program by expecting a Statement.
	/// @return the Program Statement.
	private DeclarationScope doParseProgram(SimulaBuilder simBuilder) {
		String sourceName = simBuilder.lspDocument.sourceName;
		BlockDeclaration dummyBlock = new MaybeBlockDeclaration(new Identifier(sourceName));
		
		LexToken beginToken = simBuilder.getCurrentParserToken();
		Util.println("\nProgramModule.doParseProgram: BEGIN DummyBlock, beginToken=" + beginToken);
		dummyBlock.tokenRange.setFirstParserToken(beginToken);

		dummyBlock.isMainModule = true;
		dummyBlock.declarationKind = ObjectKind.SimulaProgram;
		Statement program = Statement.acceptStatement(simBuilder);
		dummyBlock.statements.add(program);
//		simBuilder.getRoot().printPsiTree("DONE ProgramModule.doParseProgram");
		
		LexToken endToken = simBuilder.getPrevParserToken();
		Util.println("ProgramModule.doParseProgram: ENDOF DummyBlock, endToken=" + endToken);
		dummyBlock.tokenRange.setLastParserToken(endToken);

		return dummyBlock;
	}

	@Override
	public void doChecking() {
		if(IS_SEMANTICS_CHECKED()) return;
		LspGlobal.enterScope(mainModule);
		sysin.doChecking();
//		Util.println("ProgramModule.doChecking: BEFORE SYSOUT: sysout.meaning="+sysout.meaning);
		sysout.doChecking();
//		Util.println("ProgramModule.doChecking: AFTER SYSOUT: sysout.meaning="+sysout.meaning);
//		Util.IERR("");
		mainModule.doChecking();
		SET_SEMANTICS_CHECKED();
	}
	

	public List<FoldingRange> getFoldingRanges() {
		List<FoldingRange> foldingRanges = new ArrayList<FoldingRange>();
		Util.println("ProgramModule.getFoldingRanges: " + mainModule.getClass().getSimpleName() + " " + mainModule);
//		for(Declaration decl:mainModule.declarationList) {
//			Util.println("ProgramModule.getFoldingRanges: treat:" + decl.getClass().getSimpleName());
//			decl.accumFoldingRanges(foldingRanges);
//		}
		mainModule.accumFoldingRanges(foldingRanges);
		return foldingRanges;
	}

  
	@Override
	public void doJavaCoding(final SimulaCoder simCoder) { mainModule.doJavaCoding(simCoder); }

	/// Create Java ClassFile.
	/// @throws IOException if something went wrong
	public void createJavaClassFile(final SimulaCoder simCoder) throws IOException {
		LspGlobal.setSourceLineNumber(firstLineNumber());
		mainModule.createJavaClassFile(simCoder);
	}

	@Override
	public void print(final int indent) { mainModule.print(0); }

	@Override
	public void printTree(final int indent) {
		Util.println("BASICIO");
		Util.println("    ... Standard Classes and Procedures");
		for(Declaration decl:StandardClass.BASICIO.declarationList) {
			if(decl instanceof StandardProcedure) ; // Nothing
			else if(decl instanceof StandardClass) ; // Nothing
			else decl.printTree(1);
		}
		Util.println("=================================================================");
	}
	
	@Override
	public String toString() {
		return (mainModule==null)?"MAIN":mainModule.identifierValue();
	}
	
}
