/*
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package net.arcatanium.regalo;

import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.theme.Theme;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@Theme("regalo")
public class RegaloApplication implements AppShellConfigurator {

	public static void main(String[] args) {
		SpringApplication.run(RegaloApplication.class, args);
	}

	@Override
	public void configurePage(AppShellSettings settings) {
		settings.addLink("preconnect", "https://fonts.googleapis.com");
		settings.addLink("preconnect", "https://fonts.gstatic.com");
		settings.addLink("stylesheet", "https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap");
	}
}
