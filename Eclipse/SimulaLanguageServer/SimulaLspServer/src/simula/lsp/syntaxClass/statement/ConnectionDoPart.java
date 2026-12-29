/// (CC) This work is licensed under a Creative Commons
/// Attribution 4.0 International License.
/// 
/// You find a copy of the License on the following
/// page: https://creativecommons.org/licenses/by/4.0/
package simula.lsp.syntaxClass.statement;

import java.io.IOException;
import java.lang.classfile.CodeBuilder;

import simula.lsp.builder.AttributeInputStream;
import simula.lsp.builder.AttributeOutputStream;
import simula.lsp.builder.token.Identifier;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.SyntaxElement;
import simula.lsp.syntaxClass.Type;
import simula.lsp.syntaxClass.declaration.ClassDeclaration;
import simula.lsp.syntaxClass.declaration.ConnectionBlock;
import simula.lsp.syntaxClass.expression.AssignmentOperation;
import simula.lsp.utilities.ObjectKind;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

/// Utility class to hold the single Connection do-part.
///
/// Link to GitHub: <a href=
/// "https://github.com/portablesimula/WorkSpaces/blob/main/Eclipse/SimulaProjects/Simula/src/simula/compiler/syntaxClass/statement/ConnectionDoPart.java">
/// <b>Source File</b></a>.
/// 
/// @author Øystein Myhre Andersen
public class ConnectionDoPart extends SyntaxElement {
	
	/// The associated connection statement.
	ConnectionStatement connectionStatement;
	
	/// The associated connection block.
	public ConnectionBlock connectionBlock;

	/// Create a new do-part.
	/// @param connectionStatement The owner.
	/// @param connectionBlock The associated connection block
	/// @param statement the statement after DO
	ConnectionDoPart(final ConnectionStatement connectionStatement, final ConnectionBlock connectionBlock,final Statement statement) {
		this.connectionStatement = connectionStatement;
		this.connectionBlock = connectionBlock; // this.statement=statement;
//		this.tokenRange.setRange(connectionBlock.tokenRange);
//		this.tokenRange.setRange(statement.tokenRange);
		connectionBlock.setStatement(statement);
		if (Option.internal.TRACE_PARSE)
			Util.TRACE("NEW ConnectionDoPart: " + toString());
	}

	/// Perform semantic checking.
	public void doChecking() {
		Type type = connectionStatement.inspectVariableDeclaration.type;
		Identifier refIdentifier = type.getRefIdent();
		if (refIdentifier == null) {
			Util.diagnosticError(this, "The Variable " + connectionStatement.inspectedVariable + " is not ref() type");
		}
		ClassDeclaration classDeclaration = AssignmentOperation.getQualification(refIdentifier);
		if(classDeclaration != null) {
			connectionBlock.setClassDeclaration(classDeclaration);
		} else if(refIdentifier != null) {
			Util.diagnosticError(this, "Illegal connection variable: " + refIdentifier.value + " is not a class");			
		}
		
		connectionBlock.doChecking();
		SET_SEMANTICS_CHECKED();
	}

	/// Perform Java coding.
	/// @param first true if coding the first when-part
	public void doCoding(final SimulaCoder simCoder, final boolean first) {
		ASSERT_SEMANTICS_CHECKED();
		connectionBlock.doJavaCoding(simCoder);
	}

	@Override
	public void buildByteCode(SimulaCoder simCoder, CodeBuilder codeBuilder) {
		ASSERT_SEMANTICS_CHECKED();
		connectionBlock.buildByteCode(simCoder, codeBuilder);
		codeBuilder.goto_(connectionStatement.endLabel);
	}

	/// Utility print method.
	/// @param indent the indent
	@Override
	public void printTree(final int indent) {
    	String spc=edTreeIndent(indent);
		Util.println(spc + "DO " + connectionBlock.statement);
		connectionBlock.printTree(indent);
	}

	@Override
	public String toString() {
		return (connectionBlock.toString());
	}

	// ***********************************************************************************************
	// *** Attribute File I/O
	// ***********************************************************************************************
	/// Default constructor used by Attribute File I/O
	protected ConnectionDoPart() {
		this.tokenRange.owner = null;
	}

	@Override
	public void writeObject(AttributeOutputStream oupt) throws IOException {
		Util.TRACE_OUTPUT("writeDoPart: " + this);
		oupt.writeKind(ObjectKind.ConnectionDoPart);
		oupt.writeShort(OBJECT_SEQU);
		// *** SyntaxElement
		
		// *** ConnectionDoPart
		oupt.writeObj(connectionStatement);
		oupt.writeObj(connectionBlock);
	}
	
	/// Read and return a ConnectionDoPart object.
	/// @param inpt the AttributeInputStream to read from
	/// @return the ConnectionDoPart object read from the stream.
	/// @throws IOException if something went wrong.
	public static ConnectionDoPart readObject(final AttributeInputStream inpt) throws IOException {
		ConnectionDoPart dop = new ConnectionDoPart();
		dop.OBJECT_SEQU = inpt.readSEQU(dop);
		// *** SyntaxElement

		// *** ConnectionDoPart
		dop.connectionStatement = (ConnectionStatement) inpt.readObj();
		dop.connectionBlock = (ConnectionBlock) inpt.readObj();
		Util.TRACE_INPUT("ConnectionDoPart: " + dop);
		return(dop);
	}
	
}

