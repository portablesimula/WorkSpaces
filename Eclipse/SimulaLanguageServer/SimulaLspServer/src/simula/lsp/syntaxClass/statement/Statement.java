/// (CC) This work is licensed under a Creative Commons
/// Attribution 4.0 International License.
/// 
/// You find a copy of the License on the following
/// page: https://creativecommons.org/licenses/by/4.0/
package simula.lsp.syntaxClass.statement;

import java.lang.classfile.CodeBuilder;

import simula.lsp.LspDocument;
import simula.lsp.builder.JavaSourceFileCoder;
import simula.lsp.builder.Parse;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.builder.token.Identifier;
import simula.lsp.builder.token.LexToken;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.SyntaxElement;
import simula.lsp.syntaxClass.declaration.DeclarationScope;
import simula.lsp.syntaxClass.declaration.LabelDeclaration;
import simula.lsp.syntaxClass.declaration.MaybeBlockDeclaration;
import simula.lsp.syntaxClass.declaration.PrefixedBlockDeclaration;
import simula.lsp.syntaxClass.expression.Expression;
import simula.lsp.syntaxClass.expression.VariableExpression;
import simula.lsp.utilities.KeyWord;
import simula.lsp.utilities.LabelList;
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.ObjectList;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

/// Statement.
/// 
/// <pre>
/// 
/// Simula Standard: Chapter 4: Statements
/// 
///  Statement
///         =  { label : }  unconditional-statement
///         |  { label : }  conditional-statement
///         |  { label : }  for-statement
/// 
///     Unconditional-statement
///         =  assignment-statement  NOTE: Treated as a binary operation
///         |  while-statement
///         |  goto-statement
///         |  procedure-statement
///         |  object-generator
///         |  connection-statement
///         |  compound-statement
///         |  block
///         |  dummy-statement
///         |  activation-statement
/// 
/// </pre>
/// 
/// Link to GitHub: <a href=
/// "https://github.com/portablesimula/WorkSpaces/blob/main/Eclipse/SimulaProjects/Simula/src/simula/compiler/syntaxClass/statement/Statement.java">
/// <b>Source File</b></a>.
/// 
/// @author SIMULA Standards Group
/// @author Øystein Myhre Andersen
public abstract class Statement extends SyntaxElement {
	
	private final static boolean TESTING_TOKEN_RANGE = true;
	
	/// Parse a statement.
	/// @return the statement
	public static Statement acceptStatement(SimulaBuilder simBuilder) {
		LexToken beginToken = simBuilder.getCurrentParserToken();
		Util.println("\nStatement.acceptStatement: BEGIN beginToken=" + beginToken);
		ObjectList<LabelDeclaration> labels = null;
		if (Option.internal.TRACE_PARSE) {
			int lineNumber=Parse.getCurrentParserToken(simBuilder).lineNumber;
			Util.TRACE("Statement.acceptStatement: LabeledStatement: lineNumber="+lineNumber+", current=" + Parse.getCurrentParserToken(simBuilder));//	+ ", prev=" + PsiParse.prevToken);
		}
//		Util.println("Statement.acceptStatement: LabeledStatement: current=" + Parse.getCurrentParserToken(simBuilder));//	+ ", prev=" + PsiParse.prevToken);
		Statement statement = null;
		Identifier mayBeLabel = Parse.acceptIdentifier(simBuilder);
		LOOP:while (mayBeLabel != null) {
//			Util.println("\n\nStatement.acceptStatement: MAYBE LABEL IDENTIFIER: " + mayBeLabel);
			if(Parse.accept(simBuilder, KeyWord.COLON)) {
				if (labels == null)	labels = new ObjectList<LabelDeclaration>();
				LabelDeclaration label = new LabelDeclaration(mayBeLabel);
				labels.add(label);
				DeclarationScope scope = LspGlobal.getCurrentScope();
				if(scope.labelList == null) scope.labelList = new LabelList(scope); 
				scope.labelList.add(label);
			} else break LOOP;
			mayBeLabel = Parse.acceptIdentifier(simBuilder);
		}
		
		if(mayBeLabel != null) {
			// Got identifier without colon. PushBack the identifier
			Parse.saveCurrentToken(simBuilder);
		}
		statement = acceptUnlabeledStatement(simBuilder);
		
		if (labels != null) {
//			Util.println("Statement.acceptStatement: LABELS: " + labels);
//			Util.println("Statement.acceptStatement: prevParserToken: " + simBuilder.prevParserToken());
			statement = new LabeledStatement(labels, statement);
			LexToken endToken = simBuilder.getCurrentParserToken();
			statement.tokenRange.setRange(beginToken, endToken);
//			Util.println("Statement.acceptStatement: DONE LabeledStatement: " + statement);				
		}
		if(statement != null) {
			if(! TESTING_TOKEN_RANGE) {
				LexToken endToken = simBuilder.getCurrentParserToken();
				statement.tokenRange.setRange(beginToken, endToken);
				Util.println("Statement.acceptStatement: ENDOF endToken=" + endToken);
//				Util.println("Declaration.acceptstatement: " + statement.getClass().getSimpleName() + " range = " + Util.edRange(statement.getLexRange()));
			}
		}
//		Util.println("Statement.acceptStatement: DONE: " + statement);
		return (statement);
	}

	private static Statement acceptUnlabeledStatement(SimulaBuilder simBuilder) {
		LexToken simToken = Parse.getCurrentParserToken(simBuilder);
		if(Option.TRACE_ACCEPT_STATEMENT > 1) Util.println("\nStatement.acceptUnlabeledStatement: "+simToken);
		Statement statement = null;
		int keyWord = simToken.keyWord;
		
		LexToken beginToken = simBuilder.getCurrentParserToken();
//		Util.println("\nStatement.acceptUnlabeledStatement(1): keyWord=" + KeyWord.edit(keyWord) + " " + simToken);
		switch(keyWord) {
			case KeyWord.BEGIN:
				// case KeyWord.BEGIN: PsiParse.nextToken(); return (new MaybeBlockDeclaration(null).expectMaybeBlock(lineNumber));
				if(Option.TRACE_ACCEPT_STATEMENT > 1)
					Util.println("\nStatement.acceptUnlabeledStatement: BEGIN ==> parseBlock");

				MaybeBlockDeclaration block = new MaybeBlockDeclaration(null);
				block.expectMaybeBlock(simBuilder);
				statement = new BlockStatement(block, "Statement.acceptUnlabeledStatement: BEGIN ==> parseBlock");
				break;
				
			case KeyWord.IF:		 statement = ConditionalStatement.of(simBuilder); break;
		    case KeyWord.GO,
		         KeyWord.GOTO:		 statement = new GotoStatement(simBuilder, keyWord); break;
		    case KeyWord.FOR:		 statement = ForStatement.of(simBuilder); break;
		    case KeyWord.WHILE:		 statement = WhileStatement.of(simBuilder); break;
		    case KeyWord.INSPECT:	 statement = ConnectionStatement.of(simBuilder); break;
		    case KeyWord.SWITCH:	 if(LspDocument.EXTENSIONS) {
		    							 statement = SwitchStatement.of(simBuilder);
		    						 } break;
		    case KeyWord.ACTIVATE,
		         KeyWord.REACTIVATE: statement = ActivationStatement.of(simBuilder); break;
		    case KeyWord.INNER:		 statement = new InnerStatement(simBuilder, true); break;
		    case KeyWord.SEMICOLON:	 statement = DummyStatement.ofExplicit(simBuilder); break;
		    case KeyWord.END:	  // statement = DummyStatement.ofImplicit(simBuilder); break; // Dummy Statement, keep END
		    case KeyWord.EOF:		 statement = DummyStatement.ofImplicit(simBuilder); break; // Dummy Statement, keep EOF

//			case KeyWord.IDENTIFIER, KeyWord.NEW, KeyWord.THIS, KeyWord.BEGPAR:
		    case KeyWord.BEGPAR:
				// new classIdentifier ...
				// this classIdentifier ...
				// BEGPAR ????
//				Util.IERR("DETTE MÅ SKRIVES");
//				Util.STOP();
//				break;
			case KeyWord.IDENTIFIER:				
			case KeyWord.NEW:
		    case KeyWord.THIS:
				if(Option.TRACE_ACCEPT_STATEMENT > 2) {
//					Util.println("\nStatement.acceptUnlabeledStatement: IDENTIFIER");
//					simBuilder.printPSI("Statement.acceptUnlabeledStatement: IDENTIFIER");
				}
				
				Expression expr = Expression.acceptExpression(simBuilder);
//				Util.println("\n\nStatement.acceptUnlabeledStatement: IDENTIFIER: expr="+expr.getClass().getSimpleName()+" "+expr+" +++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++\n\n");
//				Thread.dumpStack();
				
//				if(Option.TRACE_ACCEPT_STATEMENT > 2) {
//					Util.println("\nStatement.acceptUnlabeledStatement: IDENTIFIER: expr="+expr);
//					expr.getPsiTree().printPsiTree("Statement.acceptUnlabeledStatement: IDENTIFIER");
//					simBuilder.printPSI("Statement.acceptUnlabeledStatement: IDENTIFIER: expr="+expr.getClass().getSimpleName()+" "+expr);
//				}
				
				if(expr!=null) {
					if(expr instanceof VariableExpression var) {
						if(Option.TRACE_ACCEPT_STATEMENT > 1) {
							Util.println("Statement.acceptUnlabeledStatement: GOT VariableExpression: "+var);
						}
							
						if (Parse.accept(simBuilder, KeyWord.BEGIN)) {
							PrefixedBlockDeclaration prfblk = PrefixedBlockDeclaration.expectPrefixedBlock(simBuilder, var,false);
							statement = new BlockStatement(prfblk, "Statement.acceptIdentifierStatement: GOT VariableExpression: "+var);
//							Util.println("Statement.acceptUnlabeledStatement: GOT BlockStatement: "+statement);
							break;
		      			} else {
		      				statement = new StandaloneExpression(expr);
//							Util.println("Statement.acceptUnlabeledStatement: GOT StandaloneExpression(1): "+statement);
		      				break;
	      				}
	      			} else {
	      				statement = new StandaloneExpression(expr);
//						Util.println("Statement.acceptUnlabeledStatement: GOT StandaloneExpression(2): "+statement);
	      				break;
	      			}
//					Util.println("\nStatement.acceptUnlabeledStatement: GOT STATEMENT: "+statement);
	      		}
				break;
				
			default:
		        // Error handling and consuming unknown tokens
		        Util.diagnosticError(simBuilder, simToken, "Misplaced symbol: '" + simToken.edText() + "' ignored");
		        simBuilder.getNextParserToken();
		        statement = DummyStatement.ofImplicit(simBuilder);
			break;
		}
		if(statement != null) {
			if(TESTING_TOKEN_RANGE) {
				LexToken endToken = simBuilder.getCurrentParserToken();
				statement.tokenRange.setRange(beginToken, endToken);
//				Util.println("Statement.acceptUnlabeledStatement: range = " + Util.edRange(statement.getLexRange()));
			}
		}
		return statement;
	}

	@Override
	public void doJavaCoding(final SimulaCoder simCoder) {
		LspGlobal.setSourceLineNumber(firstLineNumber());;
		ASSERT_SEMANTICS_CHECKED();
		JavaSourceFileCoder.code(simCoder,toJavaCode() + ';');
	}

	/// Build Java ByteCode.
	@Override
	public void buildByteCode(SimulaCoder simCoder, CodeBuilder codeBuilder) {
		Util.IERR("Method buildByteCode need a redefinition in "+this.getClass().getSimpleName());
	}

}
