// SPDX-License-Identifier: Apache-2.0
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     https://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
import java.sql.*;
import java.nio.file.Path;
/** One-time, idempotent H2 migration for the local prototype. Stop the app and back up its database first. */
public class MigrateNamedParts {
    public static void main(String[] args) throws Exception {
        if(args.length!=1)throw new IllegalArgumentException("Expected absolute H2 database path, without .mv.db");
        Path path=Path.of(args[0]);if(!path.isAbsolute())throw new IllegalArgumentException("Absolute database path required");
        try(var connection=DriverManager.getConnection("jdbc:h2:"+path+";IFEXISTS=TRUE","sa","");var statement=connection.createStatement()) {
            // The old standalone metadata table is unused by the demo. Do not silently orphan real metadata.
            try(var tables=connection.getMetaData().getTables(null,null,"REPOSITORYMETADATA",new String[]{"TABLE"})) {
                if(tables.next())try(var rows=statement.executeQuery("select count(*) from RepositoryMetadata")) {
                    rows.next();if(rows.getLong(1)!=0)throw new IllegalStateException("Existing standalone metadata requires explicit content migration");
                }
            }
            statement.execute("alter table Part add column if not exists PartType varchar(255)");
            int parts=statement.executeUpdate("update Part set PartType='dev.hiconic.pocidade.model.Part' where PartType is null");
            statement.execute("alter table Part alter column PartType set not null");
            statement.execute("alter table RepositoryRule add column if not exists everyone boolean default false");
            int rules=statement.executeUpdate("update RepositoryRule set everyone=false where everyone is null");
            statement.execute("alter table RepositoryRule alter column everyone set default false");
            System.out.println("Initialised existing parts: "+parts+"; private rule defaults: "+rules);
        }
    }
}
