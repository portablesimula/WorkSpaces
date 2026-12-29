/// (CC) This work is licensed under a Creative Commons
/// Attribution 4.0 International License.
/// 
/// You find a copy of the License on the following
/// page: https://creativecommons.org/licenses/by/4.0/
package simula.lsp.syntaxClass.expression;

import java.io.IOException;
import java.lang.classfile.CodeBuilder;

import simula.lsp.builder.AttributeInputStream;
import simula.lsp.builder.AttributeOutputStream;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.SyntaxElement;
import simula.lsp.syntaxClass.Type;
import simula.lsp.utilities.ObjectKind;
import simula.lsp.utilities.Util;

/// Unary Operation.
/// 
/// <pre>
/// 
/// Syntax:
/// 
///   unary-operation =  unary-operator  Expression
///   
///      unary-operator = NOT | + | -
/// </pre>
/// Link to GitHub: <a href="https://github.com/portablesimula/WorkSpaces/blob/main/Eclipse/SimulaProjects/Simula/src/simula/compiler/syntaxClass/expression/UnaryOperation.java">
/// <b>Source File</b></a>.
/// 
/// @author Øystein Myhre Andersen
public final class MissingExpression extends Expression {

	/// Create a new MissingExpression.
	public MissingExpression(final SimulaBuilder simBuilder, final String reason) {
		this.type = Type.Undef;
		this.tokenRange.setRange(simBuilder.getPrevParserToken(), simBuilder.getCurrentParserToken());
		Util.diagnosticError(this, reason);
	}

	@Override
	public void doChecking() {
//		if (IS_SEMANTICS_CHECKED())	return;
		SET_SEMANTICS_CHECKED();
	}

	// Returns true if this expression may be used as a statement.
	@Override
	public boolean maybeStatement() {
		ASSERT_SEMANTICS_CHECKED();
		return (false);
	}

	@Override
	public void buildEvaluation(final SimulaCoder simCoder, final Expression rightPart, final CodeBuilder codeBuilder) {
		ASSERT_SEMANTICS_CHECKED();
		Util.IERR("NOT IMPL");
	}

	@Override
	public String toJavaCode() {
		ASSERT_SEMANTICS_CHECKED();
		Util.IERR("NOT IMPL");
		return null;
	}

	@Override
	public String toString() {
		return ("MISSING_EXPRESSION");
	}

	// ***********************************************************************************************
	// *** Attribute File I/O
	// ***********************************************************************************************
//	/// Default constructor used by Attribute File I/O
//	private MissingExpression(final LspDocument lspDocument) {
//		super(lspDocument);
//	}

	@Override
	public void writeObject(AttributeOutputStream oupt) throws IOException {
		Util.TRACE_OUTPUT("writeUnaryOperation: " + this);
		oupt.writeKind(ObjectKind.MissingExpression);
		oupt.writeShort(OBJECT_SEQU);
		// *** SyntaxElement
		
		// *** Expression
		oupt.writeType(type);
		oupt.writeObj(backLink);
	}
	
	/// Read and return an UnaryOperation object.
	/// @param inpt the AttributeInputStream to read from
	/// @return the UnaryOperation object read from the stream.
	/// @throws IOException if something went wrong.
	public static MissingExpression readObject(final AttributeInputStream inpt) throws IOException {
		MissingExpression expr = new MissingExpression(null, null);
		expr.OBJECT_SEQU = inpt.readSEQU(expr);
		// *** SyntaxElement
		
		// *** Expression
		expr.type = inpt.readType();
		expr.backLink = (SyntaxElement) inpt.readObj();
		// *** UnaryOperation
		
		expr.tokenRange.owner = null;
		Util.TRACE_INPUT("readMissingExpression: " + expr);
		return(expr);
	}

}
