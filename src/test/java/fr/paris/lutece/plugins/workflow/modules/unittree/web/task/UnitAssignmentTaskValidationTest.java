/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.unittree.web.task;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.unittree.business.unit.Unit;
import fr.paris.lutece.plugins.unittree.exception.AssignmentNotPossibleException;
import fr.paris.lutece.plugins.workflow.modules.unittree.business.assignment.task.config.TaskUnitAssignmentConfig;
import fr.paris.lutece.plugins.workflow.modules.unittree.service.task.TaskUnitAssignmentAutomatic;
import fr.paris.lutece.plugins.workflow.modules.unittree.service.task.TaskUnitAssignmentManual;
import fr.paris.lutece.plugins.workflowcore.service.config.ITaskConfigService;
import fr.paris.lutece.plugins.workflowcore.service.task.MockTask;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * A unit assignment task refuses the action when it has no target unit (LUT-32550): the validation of the manual task form tells the agent, before the
 * workflow processes the action, and the task fails when it is processed
 */
public class UnitAssignmentTaskValidationTest extends LuteceTestCase
{
    private static final String PARAMETER_UNIT_SELECTION_ID = "task_unit_assignment_selection_id";
    private static final String PARAMETER_UNIT_ID = "task_unit_assignment_selection_from_all_unit_id";
    private static final String UNIT_SELECTION_FROM_ALL = "UnitSelectionFromAll";
    private static final String RESOURCE_TYPE = "LUT32550_RESOURCE";
    private static final int ID_RESOURCE = 1;
    private static final int ID_ROOT_UNIT = 0;
    private static final int ID_MISSING_UNIT = 987654321;
    private static final String MESSAGE_NO_TARGET_UNIT = "module.workflow.unittree.task_unit_assignment.message.noTargetUnit";

    @Inject
    private UnitAssignmentManualTaskComponent _component;

    @Inject
    @Named( "workflow-unittree.taskUnitAssignmentManual" )
    private TaskUnitAssignmentManual _task;

    @Inject
    @Named( "workflow-unittree.taskUnitAssignmentAutomatic" )
    private TaskUnitAssignmentAutomatic _automaticTask;

    @Inject
    @Named( "workflow-unittree.taskUnitAssignmentConfigService" )
    private ITaskConfigService _taskConfigService;

    @Test
    public void testActionRefusedWhenTheTargetUnitDoesNotExist( )
    {
        withConfiguredTask( ( ) -> {
            MockHttpServletRequest request = getRequest( ID_MISSING_UNIT );

            assertNotNull( _component.doValidateTask( ID_RESOURCE, RESOURCE_TYPE, request, Locale.ENGLISH, _task ) );
            assertNoTargetUnitMessage( request );
            assertThrows( AssignmentNotPossibleException.class, ( ) -> _task.findTargetUnit( ID_RESOURCE, RESOURCE_TYPE, getRequest( ID_MISSING_UNIT ) ) );
        } );
    }

    @Test
    public void testActionRefusedWithoutUnitSelection( )
    {
        withConfiguredTask( ( ) -> {
            MockHttpServletRequest request = new MockHttpServletRequest( );

            assertNotNull( _component.doValidateTask( ID_RESOURCE, RESOURCE_TYPE, request, Locale.ENGLISH, _task ) );
            assertNoTargetUnitMessage( request );
        } );
    }

    @Test
    public void testActionAcceptedWhenTheTargetUnitExists( )
    {
        withConfiguredTask( ( ) -> {
            assertNull( _component.doValidateTask( ID_RESOURCE, RESOURCE_TYPE, getRequest( ID_ROOT_UNIT ), Locale.ENGLISH, _task ) );

            Unit unit = assertDoesNotThrow( ( ) -> _task.findTargetUnit( ID_RESOURCE, RESOURCE_TYPE, getRequest( ID_ROOT_UNIT ) ) );
            assertEquals( ID_ROOT_UNIT, unit.getIdUnit( ) );
        } );
    }

    @Test
    public void testAutomaticTaskWithoutUnitSelectionHasNoTargetUnit( )
    {
        int nIdTask = MockTask.create( ).getId( );
        _automaticTask.setId( nIdTask );

        TaskUnitAssignmentConfig config = new TaskUnitAssignmentConfig( );
        config.setIdTask( nIdTask );
        config.setAssignmentType( "create" );
        _taskConfigService.create( config );

        try
        {
            assertThrows( AssignmentNotPossibleException.class,
                    ( ) -> _automaticTask.findTargetUnit( ID_RESOURCE, RESOURCE_TYPE, new MockHttpServletRequest( ) ) );
        }
        finally
        {
            _taskConfigService.remove( nIdTask );
        }
    }

    private static void assertNoTargetUnitMessage( MockHttpServletRequest request )
    {
        AdminMessage message = AdminMessageService.getMessage( request );

        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        assertEquals( I18nService.getLocalizedString( MESSAGE_NO_TARGET_UNIT, Locale.ENGLISH ), message.getText( Locale.ENGLISH ) );
    }

    /**
     * Runs a test with a manual assignment task configured with the selection of a unit among all the units
     */
    private void withConfiguredTask( Runnable test )
    {
        int nIdTask = MockTask.create( ).getId( );
        _task.setId( nIdTask );

        TaskUnitAssignmentConfig config = new TaskUnitAssignmentConfig( );
        config.setIdTask( nIdTask );
        config.setAssignmentType( "create" );
        config.setUnitSelections( List.of( UNIT_SELECTION_FROM_ALL ) );
        _taskConfigService.create( config );

        try
        {
            test.run( );
        }
        finally
        {
            _taskConfigService.remove( nIdTask );
        }
    }

    private static MockHttpServletRequest getRequest( int nIdUnit )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_UNIT_SELECTION_ID, UNIT_SELECTION_FROM_ALL );
        request.addParameter( PARAMETER_UNIT_ID, String.valueOf( nIdUnit ) );

        return request;
    }
}
