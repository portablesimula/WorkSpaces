/// (CC) This work is licensed under a Creative Commons
/// Attribution 4.0 International License.
/// 
/// You find a copy of the License on the following
/// page: https://creativecommons.org/licenses/by/4.0/
package simula.lsp.syntaxClass.statement;

import java.io.IOException;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.Label;
import java.util.List;

import org.eclipse.lsp4j.FoldingRange;

import simula.lsp.builder.AttributeInputStream;
import simula.lsp.builder.AttributeOutputStream;
import simula.lsp.builder.JavaSourceFileCoder;
import simula.lsp.builder.Parse;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.Type;
import simula.lsp.syntaxClass.expression.Expression;
import simula.lsp.utilities.KeyWord;
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.ObjectKind;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

/// Conditional Statement.
/// 
/// <pre>
/// 
/// Simula Standard: 4.2 Conditional statement
/// 
///   conditional-statement = if-clause { Label : } for-statement
///                         | if-clause { Label : } unconditional-statement  [ ELSE statement ]
///                         
///     if-clause = IF boolean-expression THEN
/// 
/// </pre>
/// Link to GitHub: <a href=
/// "https://github.com/portablesimula/WorkSpaces/blob/main/Eclipse/SimulaProjects/Simula/src/simula/compiler/syntaxClass/statement/ConditionalStatement.java">
/// <b>Source File</b></a>.
/// 
/// @author SIMULA Standards Group
/// @author Øystein Myhre Andersen
public final class ConditionalStatement extends Statement {
	
	/// The if-clause condition
	private Expression condition;
	
	/// The then-statement
	private Statement thenStatement;
	
	/// The else-statement
	private Statement elseStatement;

	/// Create a new ConditionalStatement.
	/// @param line the source line number
	private ConditionalStatement() {
	}
	
	static ConditionalStatement of(SimulaBuilder simBuilder) {
		ConditionalStatement conn = new ConditionalStatement();
//		SimulaBuilder simBuilder = conn.getSimBuilder();
		int lno = simBuilder.getSourceLineNumber();
//		Util.println("NEW ConditionalStatement: "+simBuilder.getSourceLineNumber());
		if (Option.internal.TRACE_PARSE) Util.TRACE("Line " + lno + ": BEGIN IfStatement: ");
		simBuilder.consume(KeyWord.IF); //  (add it to tokenList)

		conn.condition = Expression.expectExpression(simBuilder, "if-condition");
		Parse.expect(simBuilder, KeyWord.THEN);
		Statement elseStatement = null;
		if (Parse.accept(simBuilder, KeyWord.ELSE)) {
			conn.thenStatement = DummyStatement.ofImplicit(simBuilder);
			elseStatement = Statement.acceptStatement(simBuilder);
		} else {
		    conn.thenStatement = Statement.acceptStatement(simBuilder);
		    if (Parse.accept(simBuilder, KeyWord.ELSE)) {
			    elseStatement = Statement.acceptStatement(simBuilder);
		    }
		}
		conn.elseStatement=elseStatement;
		if (Option.internal.TRACE_PARSE)
			Util.TRACE("Line " + simBuilder.getSourceLineNumber() + ": DONE IfStatement started at line: " + lno + ": " + conn);
		return conn;
	}

	@Override
	public void print(final int indent) {
    	String spc=edIndent(indent);
		StringBuilder s = new StringBuilder(spc);
		s.append("IF ").append(condition);
		Util.println(s.toString());
		Util.println(spc + "THEN ");
		thenStatement.print(indent + 1);
		if (elseStatement != null) {
			Util.println(spc + "ELSE ");
			elseStatement.print(indent + 1);
		}
	}

	@Override
	public void doChecking() {
		if (IS_SEMANTICS_CHECKED())	return;
//		Util.println("ConditionalStatement.doChecking: " + condition.getClass().getSimpleName() + "  " + this);
		condition.doChecking();
		condition.backLink=this; // To ensure _RESULT from functions
		if (condition.type == null || condition.type.keyWord != Type.T_BOOLEAN) {
			if(condition.type != Type.Undef )
				Util.diagnosticError(condition, "Condition is not of Type Boolean, but: " + condition.type);
		}
		thenStatement.doChecking();
		if (elseStatement != null) {
			elseStatement.doChecking();
		}
		SET_SEMANTICS_CHECKED();
	}

	@Override
	public void accumFoldingRanges(List<FoldingRange> foldingRanges) {
		super.accumFoldingRanges(foldingRanges);
		thenStatement.accumFoldingRanges(foldingRanges);
		if (elseStatement != null) {
			elseStatement.accumFoldingRanges(foldingRanges);
		}
	}
	
	@Override
	public void doJavaCoding(final SimulaCoder simCoder) {
		LspGlobal.setSourceLineNumber(firstLineNumber());;
		ASSERT_SEMANTICS_CHECKED();
		JavaSourceFileCoder.code(simCoder,"if(_VALUE(" + condition.toJavaCode() + ")) {");
		thenStatement.doJavaCoding(simCoder);
		if (elseStatement != null) {
			JavaSourceFileCoder.code(simCoder,"} else {");
			elseStatement.doJavaCoding(simCoder);
			JavaSourceFileCoder.code(simCoder,"}");
		} else
			JavaSourceFileCoder.code(simCoder,"}");
	}

	@Override
	public void buildByteCode(SimulaCoder simCoder, CodeBuilder codeBuilder) {
		ASSERT_SEMANTICS_CHECKED();
		condition.buildEvaluation(simCoder, null, codeBuilder);
		Label elseLabel = codeBuilder.newLabel();
		codeBuilder.ifeq(elseLabel);
		thenStatement.buildByteCode(simCoder, codeBuilder);
		if(elseStatement != null) {
			Label endLabel = codeBuilder.newLabel();
			codeBuilder.goto_(endLabel);
			codeBuilder.labelBinding(elseLabel);
			elseStatement.buildByteCode(simCoder, codeBuilder);
			codeBuilder.labelBinding(endLabel);
		} else codeBuilder.labelBinding(elseLabel);
	}
	
	@Override
	public void printTree(final int indent) {
		Util.println(edTreeIndent(indent)+"IF " + condition + " THEN");
		thenStatement.printTree(indent + 1);
		if(elseStatement != null) {
			Util.println(edTreeIndent(indent)+"ELSE");
			elseStatement.printTree(indent + 1);
		}
	}

	@Override
	public String toString() {
		return "IF " + condition + " THEN " + thenStatement + " ELSE "	+ elseStatement + ';';
	}
	

	// ***********************************************************************************************
	// *** Attribute File I/O
	// ***********************************************************************************************
//	/// Default constructor used by Attribute File I/O
//	private ConditionalStatement(final LspDocument lspDocument) {
//		super(lspDocument);
//	}

	@Override
	public void writeObject(AttributeOutputStream oupt) throws IOException {
		Util.TRACE_OUTPUT("writeConditionalStatement: " + this);
		oupt.writeKind(ObjectKind.ConditionalStatement);
		oupt.writeShort(OBJECT_SEQU);
		// *** SyntaxElement
		
		// *** ConditionalStatement
		oupt.writeObj(condition);
		oupt.writeObj(thenStatement);
		oupt.writeObj(elseStatement);
	}

	/// Read and return a ConditionalStatement object.
	/// @param inpt the AttributeInputStream to read from
	/// @return the ConditionalStatement object read from the stream.
	/// @throws IOException if something went wrong.
	public static ConditionalStatement readObject(final AttributeInputStream inpt) throws IOException {
		ConditionalStatement stm = new ConditionalStatement();
		stm.OBJECT_SEQU = inpt.readSEQU(stm);
		// *** SyntaxElement
		
		// *** ConditionalStatement
		stm.condition = (Expression) inpt.readObj();
		stm.thenStatement = (Statement) inpt.readObj();
		stm.elseStatement = (Statement) inpt.readObj();

		stm.tokenRange.owner = null;
		Util.TRACE_INPUT("ConditionalStatement: " + stm);
		return(stm);
	}

}
