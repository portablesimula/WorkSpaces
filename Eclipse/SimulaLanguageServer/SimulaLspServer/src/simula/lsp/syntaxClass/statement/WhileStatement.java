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
import simula.lsp.syntaxClass.expression.Constant;
import simula.lsp.syntaxClass.expression.Expression;
import simula.lsp.utilities.KeyWord;
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.ObjectKind;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

/// While Statement.
/// 
/// <pre>
/// 
/// Simula Standard: 4.3 While-statement
/// 
///   while-statement = WHILE Boolean-expression DO Statement
/// 
/// </pre>
/// Link to GitHub: <a href=
/// "https://github.com/portablesimula/WorkSpaces/blob/main/Eclipse/SimulaProjects/Simula/src/simula/compiler/syntaxClass/statement/WhileStatement.java">
/// <b>Source File</b></a>.
/// 
/// @author SIMULA Standards Group
/// @author Øystein Myhre Andersen
public final class WhileStatement extends Statement {
	/// The WHILE condition
	private Expression condition;
	
	/// The statement after DO
	private Statement doStatement;
	
	static WhileStatement of(SimulaBuilder simBuilder) {
		WhileStatement stm = new WhileStatement();
//		SimulaBuilder simBuilder = stm.getSimBuilder();
		simBuilder.consume(KeyWord.WHILE); //  (add it to tokenList)

//		if (Option.internal.TRACE_PARSE)
//			Util.TRACE("Parse WhileStatement: line="+line+", current=" + PsiParse.currentLexToken(simBuilder));
		stm.condition = Expression.expectExpression(simBuilder, "while");
		Parse.expect(simBuilder, KeyWord.DO);
		stm.doStatement = Statement.acceptStatement(simBuilder);
		if (Option.internal.TRACE_PARSE)	Util.TRACE("Line "+stm.firstLineNumber()+": WhileStatement: "+stm);
		return stm;
	}

	@Override
	public void doChecking() {
		if (IS_SEMANTICS_CHECKED())	return;
		LspGlobal.setSourceLineNumber(firstLineNumber());;
		condition.doChecking(); condition.backLink=this;
		if (condition.type == null || condition.type.keyWord != Type.T_BOOLEAN) Util.diagnosticError(condition, "While condition is not Boolean");
		doStatement.doChecking();
		SET_SEMANTICS_CHECKED();
	}

	@Override
	public void accumFoldingRanges(List<FoldingRange> foldingRanges) {
		super.accumFoldingRanges(foldingRanges);
		doStatement.accumFoldingRanges(foldingRanges);
	}

	@Override
	public void doJavaCoding(final SimulaCoder simCoder) {
		LspGlobal.setSourceLineNumber(firstLineNumber());;
		ASSERT_SEMANTICS_CHECKED();
		JavaSourceFileCoder.code(simCoder,"while(" + condition.toJavaCode() + ") {");
		doStatement.doJavaCoding(simCoder);
		if(isWhileTrueDo())
			JavaSourceFileCoder.code(simCoder,"if(_CTX==null) break; // Ad'Hoc to prevent JAVAC error: 'dead code' and terminate");
		JavaSourceFileCoder.code(simCoder,"}");
	}
	
	/// Check if this while statement is a 'while true do'.
	/// @return true if this while statement is a 'while true do'
	private boolean isWhileTrueDo() {
		// Check for:  while(true) do {}
		if(condition instanceof Constant cnst) return((boolean)cnst.value);
		else return(false);
	}

	@Override
	public void buildByteCode(SimulaCoder simCoder, CodeBuilder codeBuilder) {
		ASSERT_SEMANTICS_CHECKED();
		Label whlLabel = codeBuilder.newLabel();
		Label endLabel = codeBuilder.newLabel();
		codeBuilder.labelBinding(whlLabel);
		condition.buildEvaluation(simCoder, null,codeBuilder);
		codeBuilder.ifeq(endLabel);
		doStatement.buildByteCode(simCoder, codeBuilder);
		codeBuilder.goto_(whlLabel);
		codeBuilder.labelBinding(endLabel);
	}

	@Override
	public void printTree(final int indent) {
		Util.println(edTreeIndent(indent)+"WHILE " + condition + " DO");
		doStatement.printTree(indent + 1);
	}

	@Override
	public String toString() {
		return ("WHILE " + condition + " DO " + doStatement);
	}

	// ***********************************************************************************************
	// *** Attribute File I/O
	// ***********************************************************************************************

	@Override
	public void writeObject(AttributeOutputStream oupt) throws IOException {
		Util.TRACE_OUTPUT("writeWhileStatement: " + this);
		oupt.writeKind(ObjectKind.WhileStatement);
		oupt.writeShort(OBJECT_SEQU);
		// *** SyntaxElement
		
		// *** WhileStatement
		oupt.writeObj(condition);
		oupt.writeObj(doStatement);
	}

	/// Read and return a WhileStatement object.
	/// @param inpt the AttributeInputStream to read from
	/// @return the WhileStatement object read from the stream.
	/// @throws IOException if something went wrong.
	public static WhileStatement readObject(final AttributeInputStream inpt) throws IOException {
		WhileStatement stm = new WhileStatement();
		stm.OBJECT_SEQU = inpt.readSEQU(stm);
		// *** SyntaxElement
		
		// *** WhileStatement
		stm.condition  = (Expression) inpt.readObj();
		stm.doStatement = (Statement) inpt.readObj();
		
		stm.tokenRange.owner = null;
		Util.TRACE_INPUT("WhileStatement: " + stm);
		return(stm);
	}
	
}
