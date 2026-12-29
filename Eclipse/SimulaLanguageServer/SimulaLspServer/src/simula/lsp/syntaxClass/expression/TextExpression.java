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
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.ObjectKind;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.RTS;
import simula.lsp.utilities.Util;

/// Text expression.
/// 
/// <pre>
/// Simula Standard: 3.7 Text expressions
/// 
///    text-expression
///        =  simple-text-expression
///        |  if-clause  simple-text-expression  else  text-expression
/// 
///    simple-text-expression
///        =  text-primary  {  &  text-primary  }
/// 
///    text-primary
///        =  notext
///        |  string
///        |  variable
///        |  function-designator
///        |  "("  text-expression  ")"
/// </pre>
/// 
/// A text expression is of type text. It is a rule for obtaining an
/// identification of a text variable. Apart from possible if-clauses, all
/// constituents of a text expression must be of type text.
/// 
/// Each textual occurrence of a non-empty string corresponds to a unique
/// constant main text frame. A given occurrence always references that same
/// frame, while different occurrences of the same non-empty string always
/// reference different text frames.
/// 
/// The empty string ("") is textually equivalent to notext.
/// 
/// 
/// Simula Standard: 3.7.1 Text concatenation
/// 
/// The operator & permits text concatenation. The simple text expression "TP1 &
/// TP2 & ... & TPn", where TPi is a text primary (1<=i<=n), references a new
/// alterable main frame whose contents is formed by concatenating copies of the
/// frames referenced by TP1, TP2, ... , TPn (in that order). The expression is
/// equivalent to CONCATENATE_n(T1,T2,...,Tn) defined by
/// 
/// <pre>
///    text procedure CONCATENATE_ _n(T1,T2,...,Tn);  text T1,T2,...,Tn;
///    begin  text temp;
///        CONCATENATE_ _n :- temp :- blanks(T1.length+T2.length+ ... +Tn.length);
///        temp.sub(1,t1.length) := T1;
///        temp.sub(1+T1.length,T2.length) := T2;
///        ...
///        temp.sub(1+T1.length+T2.length+... ,Tn.length) := Tn;
///    end;
/// </pre>
/// 
/// Note: It follows that the text primary constituents of a simple text
/// expression are evaluated in strict lexical order. The evaluation of Ti may
/// influence the result of evaluating Tj, if i<j (due to the specified "by
/// reference" transmission of parameters to the procedures CONCATENATE_n).
/// Observe further that it follows from the syntax (cfr. 3.1.5) that . is
/// evaluated before &, thus the two expressions "T1 & T2.sub(1,2) & T3.main" and
/// "T1 & (T2.sub(1,2)) & (T3.main)" are equivalent.
/// 
/// Link to GitHub: <a href=
/// "https://github.com/portablesimula/WorkSpaces/blob/main/Eclipse/SimulaProjects/Simula/src/simula/compiler/syntaxClass/expression/TextExpression.java">
/// <b>Source File</b></a>.
/// 
/// @author Simula Standard
/// @author Øystein Myhre Andersen
public final class TextExpression extends Expression {
	
	/// The left hand side of &
	private Expression lhs;
	
	/// The right hand side of &
	private Expression rhs;

	/// Create a new TextExpression
	/// @param lhs left hand side
	/// @param rhs rigth hand side
	TextExpression(final SimulaBuilder simBuilder, final Expression lhs, final Expression rhs) {
		this.lhs = lhs; this.rhs = rhs;
		if (this.lhs == null) {
			this.lhs = new MissingExpression(simBuilder, "Missing operand before &");
		}
		if (this.rhs == null) {
			this.rhs = new MissingExpression(simBuilder, "Missing operand after &");
		}
		this.lhs.backLink = this.rhs.backLink = this;
//		this.tokenRange = new LexTokenRange(this.lhs.getFirstParserToken(), this.rhs.getLastParserToken());
		this.tokenRange.setRange(this.lhs.getFirstParserToken(), this.rhs.getLastParserToken());
		
//		Util.println("NEW TextExpression: tokenRange="+tokenRange);
//		Util.println("NEW TextExpression: simBuilder="+tokenRange.getSimBuilder());
//		Util.println("NEW TextExpression: this.lhs="+this.lhs.getClass().getSimpleName()+"  "+this.lhs);
	}

	@Override
	public void doChecking() {
		if (IS_SEMANTICS_CHECKED()) return;
		LspGlobal.setSourceLineNumber(firstLineNumber());
		if (Option.internal.TRACE_CHECKER)
			Util.TRACE("BEGIN TextOperation" + toString() + ".doChecking - Current Scope Chain: " + LspGlobal.getCurrentScope().edScopeChain());
		// TEXT & TEXT
		lhs.doChecking();
		rhs.doChecking();
		if (lhs.type.keyWord != Type.T_TEXT || rhs.type.keyWord != Type.T_TEXT) {
			if(lhs.type != Type.Undef && rhs.type != Type.Undef)
				Util.diagnosticError(this, "Operand Type to Text Concatenation(&) is not Text: "+lhs.type+" & "+rhs.type);
		}
		this.type = Type.Text;
		if (Option.internal.TRACE_CHECKER)
			Util.TRACE("END TextOperation" + toString() + ".doChecking - Result type=" + this.type);
		SET_SEMANTICS_CHECKED();
	}

	// Returns true if this expression may be used as a statement.
	@Override
	public boolean maybeStatement() {
		ASSERT_SEMANTICS_CHECKED();
		return (false);
	}

	@Override
	public String toJavaCode() {
		ASSERT_SEMANTICS_CHECKED();
		return ("CONC(" + lhs.get() + ',' + rhs.get() + ')');
	}

	@Override
	public void buildEvaluation(final SimulaCoder simCoder, final Expression rightPart, final CodeBuilder codeBuilder) {
		ASSERT_SEMANTICS_CHECKED();
		codeBuilder.aload(0);
		lhs.buildEvaluation(simCoder, null,codeBuilder);
		rhs.buildEvaluation(simCoder, null,codeBuilder);
		RTS.invokevirtual_RTS_CONC(codeBuilder);
	}

	@Override
	public String toString() {
		return ("(" + lhs + " & " + rhs + ")");
	}

	// ***********************************************************************************************
	// *** Attribute File I/O
	// ***********************************************************************************************
	/// Default constructor used by Attribute File I/O
	private TextExpression() {
		this.tokenRange.owner = null;
	}

	@Override
	public void writeObject(AttributeOutputStream oupt) throws IOException {
		Util.TRACE_OUTPUT("writeTextExpression: " + this);
		oupt.writeKind(ObjectKind.TextExpression);
		oupt.writeShort(OBJECT_SEQU);
		// *** SyntaxElement
		
		// *** Expression
		oupt.writeType(type);
		oupt.writeObj(backLink);
		// *** TextExpression
		oupt.writeObj(lhs);
		oupt.writeObj(rhs);
	}
	
	/// Read and return an object.
	/// @param inpt the AttributeInputStream to read from
	/// @return the object read from the stream.
	/// @throws IOException if something went wrong.
	public static TextExpression readObject(final AttributeInputStream inpt) throws IOException {
		TextExpression expr = new TextExpression();
		expr.OBJECT_SEQU = inpt.readSEQU(expr);
		// *** SyntaxElement
		
		// *** Expression
		expr.type = inpt.readType();
		expr.backLink = (SyntaxElement) inpt.readObj();
		// *** TextExpression
		expr.lhs = (Expression) inpt.readObj();
		expr.rhs = (Expression) inpt.readObj();
		Util.TRACE_INPUT("readTextExpression: " + expr);
		return(expr);
	}

}
